package com.muyulu.aijavainterviewer.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.muyulu.aijavainterviewer.assistant.InterViewAssistant;
import com.muyulu.aijavainterviewer.common.exception.ResumeException;
import com.muyulu.aijavainterviewer.graph.InterviewGraphState;
import com.muyulu.aijavainterviewer.mapper.*;
import com.muyulu.aijavainterviewer.model.entity.*;
import com.muyulu.aijavainterviewer.model.vo.PracticeVO;
import com.muyulu.aijavainterviewer.service.InterviewGraphService;
import com.muyulu.aijavainterviewer.service.PracticeService;
import com.muyulu.aijavainterviewer.service.ResumeService;
import com.muyulu.aijavainterviewer.service.UserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** 练习：题库落库、逐题判题（命中要点>=60%判对）、分析缓存、错题自选纳入。 */
@Slf4j
@Service
public class PracticeServiceImpl implements PracticeService {

static final double PASS_RATIO = 0.6;

@Resource private UserService userService;
@Resource private ResumeService resumeService;
@Resource private InterviewGraphService interviewGraphService;
@Resource private InterViewAssistant interViewAssistant;
@Resource private PracticePoolMapper poolMapper;
@Resource private PracticeQuestionMapper questionMapper;
@Resource private PracticeAttemptMapper attemptMapper;
@Resource private MistakeBookMapper mistakeBookMapper;
@Resource private JdbcTemplate jdbcTemplate;
@Resource private PlatformTransactionManager transactionManager;

private final ObjectMapper json = new ObjectMapper();

@Override
public PracticeVO.Pool generatePool(Long userId, Integer questionCount) {
User user = userService.getById(userId);
if (user == null || user.getResumeId() == null || user.getResumeId().isBlank()) {
throw new ResumeException(30001, "请先上传简历再生成练习题库");
}
Resume resume = resumeService.lambdaQuery().eq(Resume::getResumeId, user.getResumeId()).eq(Resume::getUserId, userId).one();
if (resume == null) throw ResumeException.notFound();
String content = "专业知识：" + nz(resume.getProfessionalKnowledge())
+ "\n项目经验：" + nz(resume.getProjectExperience())
+ "\n实习经验：" + nz(resume.getInternshipExperience());
InterviewGraphState state = new InterviewGraphState();
state.setResumeContent(content);
state.setQuestionCount(questionCount!= null && questionCount > 0? Math.min(questionCount, 30): 12);
state.setUserId(userId);
state.setResumeId(user.getResumeId());
QuestionPool generated = interviewGraphService.generateQuestionPool(state);
int targetCount = state.getQuestionCount();
List<Question> questions = generated.getAllQuestions() == null? List.of(): generated.getAllQuestions().stream()
.filter(q -> q.getContent()!= null &&!q.getContent().isBlank())
.filter(q -> q.getKeyPoints()!= null && q.getKeyPoints().size() >= 3 && q.getKeyPoints().size() <= 6)
.filter(q -> q.getSuggestedAnswer()!= null &&!q.getSuggestedAnswer().isBlank())
.limit(targetCount)
.toList();
if (questions.isEmpty()) throw new ResumeException(30002, "题库生成失败，请稍后重试");

PracticePool pool = new TransactionTemplate(transactionManager).execute(status -> {
PracticePool newPool = new PracticePool();
newPool.setUserId(userId);
newPool.setResumeId(user.getResumeId());
newPool.setQuestionCount(questions.size());
newPool.setCategoryStats(writeJson(questions.stream().collect(Collectors.groupingBy(
q -> q.getCategory()!= null? q.getCategory(): "general", Collectors.collectingAndThen(Collectors.counting(), Long::intValue)))));
newPool.setCreatedTime(LocalDateTime.now());
poolMapper.insert(newPool);

int seq = 1;
for (Question q: questions) {
PracticeQuestion pq = new PracticeQuestion();
pq.setPoolId(newPool.getId());
pq.setUserId(userId);
pq.setSeq(seq++);
pq.setContent(q.getContent());
pq.setCategory(truncate(q.getCategory(), 50));
pq.setLevel(q.getLevel()!= null? q.getLevel().getDescription(): null);
pq.setKeywords(truncate(q.getKeywords(), 255));
pq.setKeyPoints(writeJson(q.getKeyPoints()));
pq.setSuggestedAnswer(truncate(q.getSuggestedAnswer(), 2000));
pq.setCreatedTime(LocalDateTime.now());
questionMapper.insert(pq);
}
log.info("练习题库落库 user={} pool={} count={}", userId, newPool.getId(), questions.size());
return newPool;
});
return buildPoolVO(userId, pool);
}

@Override
public PracticeVO.Pool currentPool(Long userId) {
PracticePool pool = poolMapper.selectOne(new LambdaQueryWrapper<PracticePool>()
.eq(PracticePool::getUserId, userId).orderByDesc(PracticePool::getId).last("limit 1"));
if (pool == null) return null;
return buildPoolVO(userId, pool);
}

private PracticeVO.Pool buildPoolVO(Long userId, PracticePool pool) {
List<PracticeQuestion> questions = questionMapper.selectList(new LambdaQueryWrapper<PracticeQuestion>()
.eq(PracticeQuestion::getPoolId, pool.getId()).orderByAsc(PracticeQuestion::getSeq));
Map<Long, PracticeAttempt> lastByQuestion = new HashMap<>();
if (!questions.isEmpty()) {
List<Long> qids = questions.stream().map(PracticeQuestion::getId).toList();
attemptMapper.selectList(new LambdaQueryWrapper<PracticeAttempt>()
.eq(PracticeAttempt::getUserId, userId).in(PracticeAttempt::getQuestionId, qids)
.orderByAsc(PracticeAttempt::getId))
.forEach(a -> lastByQuestion.put(a.getQuestionId(), a));
}
PracticeVO.Pool vo = new PracticeVO.Pool();
vo.setPoolId(pool.getId());
vo.setTotalCount(questions.size());
vo.setGeneratedAt(pool.getCreatedTime());
vo.setCategoryStats(readIntMap(pool.getCategoryStats()));
Set<Long> mistakeQuestionIds = mistakeBookMapper.selectList(new LambdaQueryWrapper<MistakeBook>()
.eq(MistakeBook::getUserId, userId).isNotNull(MistakeBook::getPracticeQuestionId))
.stream().map(MistakeBook::getPracticeQuestionId).collect(Collectors.toSet());
int practiced = 0, correct = 0, wrong = 0;
List<PracticeVO.QuestionItem> items = new ArrayList<>();
for (PracticeQuestion q: questions) {
PracticeVO.QuestionItem item = new PracticeVO.QuestionItem();
item.setId(q.getId()); item.setSeq(q.getSeq()); item.setContent(q.getContent());
item.setCategory(q.getCategory()); item.setLevel(q.getLevel()); item.setKeywords(q.getKeywords());
PracticeAttempt last = lastByQuestion.get(q.getId());
if (last!= null) {
practiced++;
if (Boolean.TRUE.equals(last.getCorrect())) correct++; else wrong++;
PracticeVO.LastResult lr = new PracticeVO.LastResult();
lr.setAttemptId(last.getId()); lr.setCorrect(last.getCorrect());
lr.setHitCount(last.getHitCount()); lr.setTotalPoints(last.getTotalPoints());
lr.setInMistakeBook(mistakeQuestionIds.contains(q.getId())); lr.setMissedPoints(readStringList(last.getMissedPoints()));
item.setLastResult(lr);
}
items.add(item);
}
vo.setQuestions(items);
vo.setPracticed(practiced); vo.setCorrectCount(correct); vo.setWrongCount(wrong);
return vo;
}

@Override
public PracticeVO.JudgeResult submitAttempt(Long userId, Long questionId, String userAnswer) {
if (questionId == null) throw new ResumeException(30004, "练习题不存在");
if (userAnswer != null && userAnswer.length() > 5000) throw new ResumeException(30006, "回答过长，请控制在5000字内");
PracticeQuestion q = questionMapper.selectById(questionId);
if (q == null ||!q.getUserId().equals(userId)) throw new ResumeException(30004, "练习题不存在");
List<String> keyPoints = readStringList(q.getKeyPoints());
String answer = userAnswer == null? "": userAnswer.trim();

PracticeAttempt attempt = new PracticeAttempt();
attempt.setUserId(userId);
attempt.setQuestionId(questionId);
attempt.setUserAnswer(answer);
attempt.setTotalPoints(keyPoints.size());
attempt.setInMistakeBook(false);
attempt.setCreatedTime(LocalDateTime.now());

if (answer.length() < 10) {
attempt.setCorrect(false);
attempt.setHitCount(0);
attempt.setMissedPoints(writeJson(keyPoints));
attempt.setAnalysis("回答过短，未覆盖答题要点。建议按要点逐条展开：先给结论，再讲原理，最后结合项目举例。");
} else {
JudgeOutcome outcome = judge(userId, q, keyPoints, answer);
attempt.setCorrect(outcome.correct);
attempt.setHitCount(outcome.hitCount);
attempt.setMissedPoints(writeJson(outcome.missedPoints));
attempt.setAnalysis(outcome.analysis);
}
attemptMapper.insert(attempt);

PracticeVO.JudgeResult vo = new PracticeVO.JudgeResult();
vo.setAttemptId(attempt.getId());
vo.setCorrect(attempt.getCorrect());
vo.setHitCount(attempt.getHitCount());
vo.setTotalPoints(attempt.getTotalPoints());
vo.setMissedPoints(readStringList(attempt.getMissedPoints()));
return vo;
}

private JudgeOutcome judge(Long userId, PracticeQuestion q, List<String> keyPoints, String answer) {
StringBuilder points = new StringBuilder();
for (int i = 0; i < keyPoints.size(); i++) points.append(i).append(". ").append(keyPoints.get(i)).append("\n");
String system = "你是严格的技术面试判题老师。逐条判断答题要点是否被候选人回答明确说到：只有回答中出现该要点的具体技术内容才算命中，泛泛套话（如先讲原理、结合场景、复盘指标）不算命中任何要点，宁可少判不可放水。每个命中必须给出回答中的原文片段作证据。只输出严格 JSON，不要其他文字：{\"hits\":[{\"index\":要点下标,\"evidence\":\"回答原文片段\"}],\"analysis\":\"回答缺陷分析，指出答到的、缺失的和表述问题，200字内\"}";
String input = "题目：" + q.getContent() + "\n答题要点：\n" + points + "候选人回答：" + answer;
String resp = interViewAssistant.chatOnce("practice_judge", userId, system, input);
return parseJudge(resp, keyPoints, answer);
}

/** 解析判题 JSON；命中>=60%判对。解析失败抛错不假判。 */
static JudgeOutcome parseJudge(String resp, List<String> keyPoints, String answer) {
try {
String s = resp == null? "": resp;
int a = s.indexOf('{'), b = s.lastIndexOf('}');
if (a < 0 || b <= a) throw new IllegalArgumentException("no json");
JsonNode node = new ObjectMapper().readTree(s.substring(a, b + 1));
Set<Integer> hit = new HashSet<>();
String normalizedAnswer = answer == null ? "" : answer.replaceAll("\\s+", "");
JsonNode hits = node.get("hits");
if (hits == null || !hits.isArray()) throw new IllegalArgumentException("hits missing");
{
hits.forEach(h -> {
JsonNode idx = h.get("index");
JsonNode ev = h.get("evidence");
if (idx != null && idx.isInt() && ev != null
&& ev.asText().replaceAll("\\s+", "").length() >= 2
&& normalizedAnswer.contains(ev.asText().replaceAll("\\s+", ""))) {
hit.add(idx.asInt());
}
});
}
if (hit.stream().anyMatch(i -> i < 0 || i >= keyPoints.size())) throw new IllegalArgumentException("hit index out of range");
List<String> missed = new ArrayList<>();
for (int i = 0; i < keyPoints.size(); i++) if (!hit.contains(i)) missed.add(keyPoints.get(i));
JudgeOutcome o = new JudgeOutcome();
o.hitCount = hit.size();
o.correct =!keyPoints.isEmpty() && (double) hit.size() / keyPoints.size() >= PASS_RATIO;
o.missedPoints = missed;
JsonNode an = node.get("analysis");
o.analysis = an!= null && an.isTextual() &&!an.asText().isBlank()? truncate(an.asText(), 1000)
: (missed.isEmpty()? "要点覆盖完整。": "缺失要点：" + String.join("；", missed));
return o;
} catch (ResumeException e) {
throw e;
} catch (Exception e) {
throw new ResumeException(30005, "判题失败，请重试");
}
}

static class JudgeOutcome {
boolean correct; int hitCount; List<String> missedPoints; String analysis;
}

@Override
public PracticeVO.Analysis analysis(Long userId, Long attemptId) {
PracticeAttempt attempt = requireAttempt(userId, attemptId);
PracticeQuestion q = questionMapper.selectById(attempt.getQuestionId());
PracticeVO.Analysis vo = new PracticeVO.Analysis();
vo.setAnalysis(attempt.getAnalysis());
vo.setSuggestedAnswer(q!= null? q.getSuggestedAnswer(): null);
vo.setMissedPoints(readStringList(attempt.getMissedPoints()));
return vo;
}

@Override
public PracticeVO.ToMistakeBook toMistakeBook(Long userId, Long attemptId) {
PracticeAttempt attempt = requireAttempt(userId, attemptId);
PracticeQuestion q = questionMapper.selectById(attempt.getQuestionId());
Long insertedId = jdbcTemplate.query(
"insert into mistake_book(id,user_id,question_content,user_answer,source,practice_question_id,missed_points,created_at,updated_at) values (?,?,?,?,?,?,?,now(),now()) on conflict (user_id,practice_question_id) where practice_question_id is not null do nothing returning id",
rs -> rs.next() ? rs.getLong(1) : null,
cn.hutool.core.util.IdUtil.getSnowflakeNextId(), userId, q != null ? q.getContent() : "", attempt.getUserAnswer(), "PRACTICE",
attempt.getQuestionId(), attempt.getMissedPoints());
PracticeVO.ToMistakeBook vo = new PracticeVO.ToMistakeBook();
if (insertedId != null) {
vo.setMistakeBookId(insertedId);
vo.setAlreadyExists(false);
} else {
MistakeBook existing = mistakeBookMapper.selectOne(new LambdaQueryWrapper<MistakeBook>()
.eq(MistakeBook::getUserId, userId)
.eq(MistakeBook::getPracticeQuestionId, attempt.getQuestionId()).last("limit 1"));
vo.setMistakeBookId(existing != null ? existing.getId() : null);
vo.setAlreadyExists(true);
}
if (!Boolean.TRUE.equals(attempt.getInMistakeBook())) {
attempt.setInMistakeBook(true);
attemptMapper.updateById(attempt);
}
return vo;
}

private PracticeAttempt requireAttempt(Long userId, Long attemptId) {
PracticeAttempt attempt = attemptMapper.selectById(attemptId);
if (attempt == null ||!attempt.getUserId().equals(userId)) throw new ResumeException(30004, "练习记录不存在");
return attempt;
}

private String nz(String s) { return s == null? "": s;}
static String truncate(String s, int max) { return s == null ? null : (s.length() > max ? s.substring(0, max) : s); }

private String writeJson(Object o) {
try { return json.writeValueAsString(o);} catch (Exception e) { return null;}
}

private List<String> readStringList(String s) {
if (s == null || s.isBlank()) return List.of();
try { return json.readValue(s, new TypeReference<List<String>>() {});}
catch (Exception e) { return List.of();}
}

private Map<String, Integer> readIntMap(String s) {
if (s == null || s.isBlank()) return Map.of();
try { return json.readValue(s, new TypeReference<Map<String, Integer>>() {});}
catch (Exception e) { return Map.of();}
}
}
