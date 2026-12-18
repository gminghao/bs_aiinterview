package com.muyulu.aijavainterviewer.controller;

import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.google.common.hash.BloomFilter;
import com.muyulu.aijavainterviewer.common.annotation.RateLimit;
import com.muyulu.aijavainterviewer.common.annotation.RequireLogin;
import com.muyulu.aijavainterviewer.model.dto.ResumeAnalyzeRequest;
import com.muyulu.aijavainterviewer.model.entity.Resume;
import com.muyulu.aijavainterviewer.model.entity.User;
import com.muyulu.aijavainterviewer.common.Result;
import com.muyulu.aijavainterviewer.model.vo.ResumeVo;
import com.muyulu.aijavainterviewer.service.ResumeService;
import com.muyulu.aijavainterviewer.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.BeanUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.muyulu.aijavainterviewer.service.ResumeFileStorage;
import com.muyulu.aijavainterviewer.service.ResumeRuleChecker;
import cn.hutool.json.JSONUtil;
import java.util.Map;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

@Slf4j
@RestController
@RequestMapping("/resume")
public class ResumeController {

    @Resource
    private ResumeService resumeService;
    @Resource
    private UserService userService;
    @Resource
    private BloomFilter<String> resumeBloomFilter;
    @Resource
    private ResumeFileStorage resumeFileStorage;
    @Resource
    private ResumeRuleChecker resumeRuleChecker;
    @Resource
    private com.muyulu.aijavainterviewer.assistant.InterViewAssistant interViewAssistant;

    private Resume myResume(HttpServletRequest request) {
        User u = userService.getLoginUser(request);
        Resume r = resumeService.lambdaQuery().eq(Resume::getUserId, u.getId())
                .eq(Resume::getIsCurrent, true).one();
        if (r != null) return r;
        if (u.getResumeId() == null) return null;
        // 回退查询必须带 userId，防 resumeId 撞/串到他人简历
        return resumeService.lambdaQuery().eq(Resume::getResumeId, u.getResumeId())
                .eq(Resume::getUserId, u.getId()).one();
    }
    private void activate(User u, Resume r) {
        resumeService.lambdaUpdate().eq(Resume::getUserId, u.getId())
                .set(Resume::getIsCurrent, false).update();
        r.setIsCurrent(true); r.setUserId(u.getId());
        resumeService.updateById(r);
        u.setResumeId(r.getResumeId()); userService.updateById(u);
    }
    @GetMapping("/list")
    @RequireLogin
    public Result<java.util.List<Map<String,Object>>> list(HttpServletRequest request) {
        User u = userService.getLoginUser(request);
        var rows = resumeService.lambdaQuery().eq(Resume::getUserId, u.getId())
                .orderByDesc(Resume::getIsCurrent).orderByDesc(Resume::getUpdateTime).list();
        var out = new java.util.ArrayList<Map<String,Object>>();
        for (Resume r : rows) {
            Map<String,Object> m = new java.util.HashMap<>();
            m.put("id", r.getId()); m.put("title", r.getTitle() != null ? r.getTitle() : r.getOriginalFilename());
            m.put("isCurrent", Boolean.TRUE.equals(r.getIsCurrent()));
            m.put("originalFilename", r.getOriginalFilename()); m.put("fileSize", r.getFileSize());
            m.put("parseStatus", r.getParseStatus());
            Object score = null;
            try { score = JSONUtil.parseObj(r.getAnalysisJson()).getByPath("scores.overall"); } catch (Exception ignored) {}
            m.put("score", score); out.add(m);
        }
        return Result.success(out);
    }
    @PostMapping("/{id}/activate")
    @Transactional
    @RequireLogin
    public Result<Boolean> activateResume(@PathVariable Long id, HttpServletRequest request) {
        User u = userService.getLoginUser(request);
        Resume r = resumeService.getById(id);
        if (r == null || !u.getId().equals(r.getUserId())) throw new com.muyulu.aijavainterviewer.common.exception.ResumeException(30004, "简历不存在");
        activate(u, r); return Result.success(true);
    }
    @DeleteMapping("/{id}")
    @Transactional
    @RequireLogin
    public Result<Boolean> deleteResume(@PathVariable Long id, HttpServletRequest request) {
        User u = userService.getLoginUser(request);
        Resume r = resumeService.getById(id);
        if (r == null || !u.getId().equals(r.getUserId())) throw new com.muyulu.aijavainterviewer.common.exception.ResumeException(30004, "简历不存在");
        boolean wasCurrent = Boolean.TRUE.equals(r.getIsCurrent())
                || (r.getResumeId() != null && r.getResumeId().equals(u.getResumeId()));
        resumeFileStorage.deleteQuietly(r.getStoredFileName());
        resumeService.removeById(id);
        if (wasCurrent) {
            Resume next = resumeService.lambdaQuery().eq(Resume::getUserId, u.getId())
                    .orderByDesc(Resume::getUpdateTime).last("limit 1").one();
            if (next != null) {
                activate(u, next);
            } else {
                // 删掉最后一份：清空当前简历指针，回到空状态可重新上传
                userService.lambdaUpdate().eq(User::getId, u.getId())
                        .set(User::getResumeId, null).update();
            }
        }
        return Result.success(true);
    }
    @PatchMapping("/{id}")
    @RequireLogin
    public Result<Boolean> renameResume(@PathVariable Long id, @RequestBody Map<String,String> body, HttpServletRequest request) {
        User u = userService.getLoginUser(request);
        Resume r = resumeService.getById(id);
        if (r == null || !u.getId().equals(r.getUserId())) throw new com.muyulu.aijavainterviewer.common.exception.ResumeException(30004, "简历不存在");
        r.setTitle(body == null || body.get("title") == null ? r.getTitle() : body.get("title")); resumeService.updateById(r);
        return Result.success(true);
    }
    static String toMarkdown(Resume r) {
        return "# 个人简历\n\n## 专业知识\n\n" + nullToEmpty(r.getProfessionalKnowledge())
                + "\n\n## 项目经验\n\n" + nullToEmpty(r.getProjectExperience())
                + "\n\n## 实习经验\n\n" + nullToEmpty(r.getInternshipExperience()) + "\n";
    }
    private static String nullToEmpty(String s) { return s == null ? "" : s; }

    /** 规则检查用最佳文本：已保存 MD > MD/TXT 原文件 > 提取三字段。 */
    private String bestResumeText(Resume r) {
        if (r.getMarkdownContent() != null && !r.getMarkdownContent().isBlank()) {
            return r.getMarkdownContent();
        }
        String type = r.getFileType() == null ? "" : r.getFileType().toLowerCase();
        if (type.equals("md") || type.equals("markdown") || type.equals("txt")) {
            Path p = resumeFileStorage.load(r.getStoredFileName());
            if (p != null) {
                try { return java.nio.file.Files.readString(p); } catch (Exception ignored) { }
            }
        }
        return nullToEmpty(r.getProfessionalKnowledge()) + "\n"
                + nullToEmpty(r.getProjectExperience()) + "\n"
                + nullToEmpty(r.getInternshipExperience());
    }

    @GetMapping("/markdown")
    @RequireLogin
    public Result<String> markdown(HttpServletRequest request) {
        Resume r = myResume(request);
        if (r == null) return Result.success(null);
        return Result.success(r.getMarkdownContent() != null && !r.getMarkdownContent().isBlank()
                ? r.getMarkdownContent() : toMarkdown(r));
    }

    @PutMapping("/markdown")
    @RequireLogin
    public Result<?> saveMarkdown(@RequestBody java.util.Map<String, Object> body, HttpServletRequest request) {
        User u = userService.getLoginUser(request);
        Resume r = myResume(request);
        if (r == null) throw new com.muyulu.aijavainterviewer.common.exception.ResumeException(30001, "请先上传简历");
        Object rid = body == null ? null : body.get("resumeId");
        // resumeId 必填：Long 全局序列化为字符串，前端回传是字符串，必须字符串比较
        if (rid == null || String.valueOf(rid).isBlank()
                || !String.valueOf(rid).equals(String.valueOf(r.getId())))
            throw new com.muyulu.aijavainterviewer.common.exception.ResumeException(30005, "内容与当前简历不一致，请刷新后再保存");
        Object contentObj = body.get("content");
        String md = contentObj == null ? "" : String.valueOf(contentObj);
        if (md.isBlank())
            throw new com.muyulu.aijavainterviewer.common.exception.ResumeException(30008, "简历内容不能为空");
        com.muyulu.aijavainterviewer.service.TokenLimitService.checkLength("简历内容", md, 20000);
        // 保存后按新内容重跑规则检查并更新综合分（AI 分沿用上次）
        String analysisJson = r.getAnalysisJson();
        try {
            ResumeRuleChecker.Result rule = resumeRuleChecker.check(md,
                    r.getProfessionalKnowledge(), r.getProjectExperience(), r.getInternshipExperience());
            Map<String, Object> ai = null;
            if (r.getAnalysisJson() != null) {
                ai = JSONUtil.parseObj(r.getAnalysisJson());
            }
            Map<String, Object> analysis = ResumeRuleChecker.toAnalysisMap(rule, ai);
            analysisJson = JSONUtil.toJsonStr(analysis);
        } catch (Exception e) { log.warn("保存后重评分失败: {}", e.getMessage()); }
        // 条件更新：仍为本人当前简历才写，只写内容/分析字段，绝不回写 isCurrent（防切走后复活串份）
        boolean updated = resumeService.lambdaUpdate()
                .eq(Resume::getId, r.getId())
                .eq(Resume::getUserId, u.getId())
                .and(w -> w.eq(Resume::getIsCurrent, true)
                        .or().eq(Resume::getResumeId, u.getResumeId()))
                .set(Resume::getMarkdownContent, md)
                .set(Resume::getAnalysisJson, analysisJson)
                .update();
        if (!updated)
            throw new com.muyulu.aijavainterviewer.common.exception.ResumeException(30005, "内容与当前简历不一致，请刷新后再保存");
        return Result.success("已保存并重新评分",
                analysisJson == null ? null : JSONUtil.parseObj(analysisJson));
    }

    @PostMapping("/rewrite")
    @RequireLogin
    @RateLimit(name = "resume_rewrite", capacity = 10, rate = 2,
            limitType = RateLimit.LimitType.USER, message = "改写过于频繁，请稍后再试")
    public Result<String> rewrite(@RequestBody java.util.Map<String, String> body, HttpServletRequest request) {
        User me = userService.getLoginUser(request);
        String text = body == null || body.get("text") == null ? "" : body.get("text").trim();
        com.muyulu.aijavainterviewer.service.TokenLimitService.checkLength("改写文本", text, 20000);
        if (text.isEmpty()) return Result.success("");
        String out = interViewAssistant.chat("rewrite-" + System.nanoTime(),
                "把下面简历改写得更专业、动词开头。严格禁止编造原文没有的数字、指标、技能和经历，原文没有的量化数据不要 invent，只能优化表达。只输出改写结果，不要解释：\n" + text, "resume_rewrite", me.getId());
        return Result.success(out.trim());
    }

    @PostMapping("/create")
    @Transactional
    @RequireLogin
    @RateLimit(
        name = "resume_upload",
        capacity = 5,
        rate = 1,
        limitType = RateLimit.LimitType.USER,
        message = "简历上传过于频繁，请稍后再试"
    )
    public Result<ResumeVo> create(@RequestParam("file") MultipartFile file, HttpServletRequest request) throws GraphRunnerException {
        //转换简历文件为文本内容
        String content = resumeService.file2Content(file);
        //分析简历
        ResumeAnalyzeRequest resumeAnalyzeRequest = new ResumeAnalyzeRequest(content);
        ResumeVo resumeVo = resumeService.getAnalyzedResume(resumeAnalyzeRequest.resumeContent(), userService.getLoginUser(request).getId());
        Resume resume = new Resume();
        BeanUtils.copyProperties(resumeVo, resume);
        //获取当前用户
        User currentUser = userService.getLoginUser(request);
        String resumeId = file.getOriginalFilename() + "_" + currentUser.getId() + "_" + System.nanoTime();
        //更新用户简历id
        currentUser.setResumeId(resumeId);
        userService.updateById(currentUser);
        resume.setResumeId(resumeId);
        resume.setOriginalFilename(file.getOriginalFilename());
        resume.setFileType(ResumeFileStorage.extensionOf(file.getOriginalFilename()));
        resume.setFileSize(file.getSize());
        resume.setParseStatus("SUCCESS");
        // 动态分析：规则检查（代码算）+ AI 建议（解析时一次调用），合并存库，刷新不重算
        try {
            ResumeRuleChecker.Result rule = resumeRuleChecker.check(content,
                    resumeVo.getProfessionalKnowledge(), resumeVo.getProjectExperience(),
                    resumeVo.getInternshipExperience());
            @SuppressWarnings("unchecked")
            Map<String, Object> aiAnalysis = resumeVo.getAnalysis() instanceof Map
                    ? (Map<String, Object>) resumeVo.getAnalysis() : null;
            Map<String, Object> analysis = ResumeRuleChecker.toAnalysisMap(rule, aiAnalysis);
            resume.setAnalysisJson(JSONUtil.toJsonStr(analysis));
            resumeVo.setAnalysis(analysis);
        } catch (Exception e) {
            log.warn("简历动态分析失败，不阻断上传: {}", e.getMessage());
        }
        try {
            resume.setStoredFileName(resumeFileStorage.save(currentUser.getId(), file));
        } catch (Exception e) {
            // 原文件保存失败不阻断解析主流程，前端会提示重新上传
            log.warn("保存简历原文件失败: {}", e.getMessage());
            resume.setStoredFileName(null);
        }
        resume.setUserId(currentUser.getId());
        resume.setTitle(file.getOriginalFilename());
        resumeService.cacheResume(resume);
        resumeBloomFilter.put(resume.getResumeId());
        resumeService.save(resume);
        activate(currentUser, resume);
        BeanUtils.copyProperties(resume, resumeVo);
        resumeVo.setHasFile(resume.getStoredFileName() != null);
        return Result.success("简历上传成功", resumeVo);
    }

    /**
     * 检查当前用户是否已经上传简历
     */
    @GetMapping("/check")
    @RequireLogin
    public Result<Boolean> checkResumeUploaded(HttpServletRequest request) {
        boolean hasResume = resumeService.getResume(request);
        return Result.success(hasResume);
    }


    /**
     * 查询当前用户简历解析结果（刷新回显）。无简历返回 data=null，不报错。
     */
    @GetMapping("/current")
    @RequireLogin
    public Result<ResumeVo> current(HttpServletRequest request) {
        User currentUser = userService.getLoginUser(request);
        if (currentUser.getResumeId() == null) {
            return Result.success(null);
        }
        Resume resume = resumeService.lambdaQuery()
                .eq(Resume::getResumeId, currentUser.getResumeId())
                .eq(Resume::getUserId, currentUser.getId()).one();
        if (resume == null) {
            return Result.success(null);
        }
        ResumeVo vo = new ResumeVo();
        BeanUtils.copyProperties(resume, vo);
        vo.setHasFile(resumeFileStorage.load(resume.getStoredFileName()) != null);
        // checks 是确定性规则结果：每次按最佳文本重算（修旧数据 {} 坑与口径偏差），评分/建议保留原值不跳变
        try {
            String text = bestResumeText(resume);
            ResumeRuleChecker.Result rule = resumeRuleChecker.check(text,
                    resume.getProfessionalKnowledge(), resume.getProjectExperience(),
                    resume.getInternshipExperience());
            Map<String, Object> ai = null;
            if (resume.getAnalysisJson() != null && !resume.getAnalysisJson().isBlank()) {
                ai = JSONUtil.parseObj(resume.getAnalysisJson());
            }
            Map<String, Object> analysis = ResumeRuleChecker.toAnalysisMap(rule, ai);
            if (ai != null && ai.get("scores") != null) {
                analysis.put("scores", ai.get("scores"));
            }
            String json = JSONUtil.toJsonStr(analysis);
            if (!json.equals(resume.getAnalysisJson())) {
                resume.setAnalysisJson(json);
                resumeService.updateById(resume);
            }
        } catch (Exception e) { log.warn("补算简历分析失败: {}", e.getMessage()); }
        if (resume.getAnalysisJson() != null && !resume.getAnalysisJson().isBlank()) {
            try {
                vo.setAnalysis(JSONUtil.parseObj(resume.getAnalysisJson()));
            } catch (Exception e) {
                log.warn("解析 analysis_json 失败: {}", e.getMessage());
            }
        }
        return Result.success(vo);
    }

    /**
     * 预览/下载当前用户简历原文件（只能访问自己的）。
     */
    @GetMapping("/file")
    @RequireLogin
    public void file(HttpServletRequest request, HttpServletResponse response) throws IOException {
        User currentUser = userService.getLoginUser(request);
        Resume resume = currentUser.getResumeId() == null ? null : resumeService.lambdaQuery()
                .eq(Resume::getResumeId, currentUser.getResumeId())
                .eq(Resume::getUserId, currentUser.getId()).one();
        Path path = resume == null ? null : resumeFileStorage.load(resume.getStoredFileName());
        if (path == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":404,\"message\":\"原文件未保存，请重新上传简历\",\"data\":null}");
            return;
        }
        String name = resume.getOriginalFilename() != null ? resume.getOriginalFilename() : path.getFileName().toString();
        response.setContentType(contentTypeOf(resume.getFileType()));
        response.setHeader("Content-Disposition",
                "inline; filename*=UTF-8''" + URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20"));
        response.setContentLengthLong(Files.size(path));
        Files.copy(path, response.getOutputStream());
    }

    private String contentTypeOf(String ext) {
        if (ext == null) return "application/octet-stream";
        return switch (ext) {
            case "pdf" -> "application/pdf";
            case "png" -> "image/png";
            case "jpg", "jpeg" -> "image/jpeg";
            case "gif" -> "image/gif";
            case "bmp" -> "image/bmp";
            case "md", "markdown", "txt" -> "text/plain;charset=UTF-8";
            default -> "application/octet-stream";
        };
    }
}
