package com.muyulu.aijavainterviewer.controller;

import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.google.common.hash.BloomFilter;
import com.muyulu.aijavainterviewer.common.Result;
import com.muyulu.aijavainterviewer.model.entity.Resume;
import com.muyulu.aijavainterviewer.model.entity.User;
import com.muyulu.aijavainterviewer.model.vo.ResumeVo;
import com.muyulu.aijavainterviewer.service.ResumeFileStorage;
import com.muyulu.aijavainterviewer.service.ResumeService;
import com.muyulu.aijavainterviewer.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResumeControllerCurrentTest {

    @Mock ResumeService resumeService;
    @Mock UserService userService;
    @Mock BloomFilter<String> resumeBloomFilter;
    @Mock ResumeFileStorage resumeFileStorage;
    @Mock HttpServletRequest request;
    @InjectMocks ResumeController controller;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(7L);
        when(userService.getLoginUser(request)).thenReturn(user);
    }

    @Test
    void currentWithoutResumeReturnsNullDataSuccess() {
        user.setResumeId(null);
        Result<ResumeVo> result = controller.current(request);
        assertEquals(200, result.getCode());
        assertNull(result.getData());
    }

    @Test
    @SuppressWarnings("unchecked")
    void currentWithResumeReturnsMetadataAndHasFile() {
        user.setResumeId("a.pdf_7");
        Resume resume = new Resume();
        resume.setResumeId("a.pdf_7");
        resume.setOriginalFilename("a.pdf");
        resume.setFileType("pdf");
        resume.setParseStatus("SUCCESS");
        resume.setStoredFileName("7_uuid.pdf");
        resume.setProfessionalKnowledge("Java");
        LambdaQueryChainWrapper<Resume> chain = mock(LambdaQueryChainWrapper.class);
        when(resumeService.lambdaQuery()).thenReturn(chain);
        when(chain.eq(any(), any())).thenReturn(chain);
        when(chain.one()).thenReturn(resume);
        when(resumeFileStorage.load("7_uuid.pdf")).thenReturn(java.nio.file.Path.of("/tmp/x.pdf"));

        Result<ResumeVo> result = controller.current(request);
        assertEquals(200, result.getCode());
        assertEquals("a.pdf", result.getData().getOriginalFilename());
        assertEquals(Boolean.TRUE, result.getData().getHasFile());
        assertEquals("Java", result.getData().getProfessionalKnowledge());
    }
}
