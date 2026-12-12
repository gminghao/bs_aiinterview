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
        if (u.getResumeId() == null) return null;
        return resumeService.lambdaQuery().eq(Resume::getResumeId, u.getResumeId()).one();
    }
    static String toMarkdown(Resume r) {
        return "# 个人简历\n\n## 专业知识\n\n" + nullToEmpty(r.getProfessionalKnowledge())
                + "\n\n## 项目经验\n\n" + nullToEmpty(r.getProjectExperience())
                + "\n\n## 实习经验\n\n" + nullToEmpty(r.getInternshipExperience()) + "\n";
    }
    private static String nullToEmpty(String s) { return s == null ? "" : s; }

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
    public Result<?> saveMarkdown(@RequestBody java.util.Map<String, String> body, HttpServletRequest request) {
        Resume r = myResume(request);
        if (r == null) throw new com.muyulu.aijavainterviewer.common.exception.ResumeException(30001, "请先上传简历");
        String md = body.getOrDefault("content", "");
        r.setMarkdownContent(md);
        // 保存后按新内容重跑规则检查并更新综合分（AI 分沿用上次）
        try {
            ResumeRuleChecker.Result rule = resumeRuleChecker.check(md,
                    r.getProfessionalKnowledge(), r.getProjectExperience(), r.getInternshipExperience());
            Map<String, Object> ai = null;
            if (r.getAnalysisJson() != null) {
                ai = JSONUtil.parseObj(r.getAnalysisJson());
            }
            Map<String, Object> analysis = ResumeRuleChecker.toAnalysisMap(rule, ai);
            r.setAnalysisJson(JSONUtil.toJsonStr(analysis));
        } catch (Exception e) { log.warn("保存后重评分失败: {}", e.getMessage()); }
        resumeService.updateById(r);
        return Result.success("已保存并重新评分", JSONUtil.parseObj(r.getAnalysisJson()));
    }

    @PostMapping("/rewrite")
    @RequireLogin
    @RateLimit(name = "resume_rewrite", capacity = 10, rate = 2,
            limitType = RateLimit.LimitType.USER, message = "改写过于频繁，请稍后再试")
    public Result<String> rewrite(@RequestBody java.util.Map<String, String> body, HttpServletRequest request) {
        userService.getLoginUser(request);
        String text = body.getOrDefault("text", "").trim();
        if (text.isEmpty()) return Result.success("");
        String out = interViewAssistant.chat("rewrite-" + System.nanoTime(),
                "把下面这段简历内容改写得更专业、量化、动词开头，只输出改写结果，不要解释：\n" + text);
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
        ResumeVo resumeVo = resumeService.getAnalyzedResume(resumeAnalyzeRequest.resumeContent());
        Resume resume = new Resume();
        BeanUtils.copyProperties(resumeVo, resume);
        //获取当前用户
        User currentUser = userService.getLoginUser(request);
        String resumeId = file.getOriginalFilename() + "_" + currentUser.getId();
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
        Resume oldResume = resumeService.getByResumeId(resume.getResumeId());
        if (oldResume != null && oldResume.getStoredFileName() != null
                && !oldResume.getStoredFileName().equals(resume.getStoredFileName())) {
            resumeFileStorage.deleteQuietly(oldResume.getStoredFileName());
        }
        if(oldResume != null){
            resumeService.updateByResumeId(resume);
        }
        else{
            //存入缓存
            resumeService.cacheResume(resume);
            //更新布隆过滤器
            resumeBloomFilter.put(resume.getResumeId());
            //存入数据库
            resumeService.save(resume);
        }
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
                .eq(Resume::getResumeId, currentUser.getResumeId()).one();
        if (resume == null) {
            return Result.success(null);
        }
        ResumeVo vo = new ResumeVo();
        BeanUtils.copyProperties(resume, vo);
        vo.setHasFile(resumeFileStorage.load(resume.getStoredFileName()) != null);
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
                .eq(Resume::getResumeId, currentUser.getResumeId()).one();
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
