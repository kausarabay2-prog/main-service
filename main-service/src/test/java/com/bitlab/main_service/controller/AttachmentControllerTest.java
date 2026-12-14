package com.bitlab.main_service.controller;

import com.bitlab.main_service.config.SecurityConfig;
import com.bitlab.main_service.config.SecurityErrorHandler;
import com.bitlab.main_service.dto.AttachmentDownload;
import com.bitlab.main_service.dto.AttachmentResponse;
import com.bitlab.main_service.exception.ResourceNotFoundException;
import com.bitlab.main_service.service.AttachmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AttachmentController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class})
@WithMockUser(roles = "ADMIN")
class AttachmentControllerTest {

    @Autowired MockMvc mockMvc;
    @MockBean AttachmentService attachmentService;
    @MockBean JwtDecoder jwtDecoder;

    private final MockMultipartFile file =
            new MockMultipartFile("file", "report.pdf", "application/pdf", "data".getBytes());

    private AttachmentResponse sample() {
        return new AttachmentResponse(1L, "report.pdf", "uuid.pdf", 5L, LocalDateTime.now());
    }

    @Test
    void upload_admin_returns201() throws Exception {
        when(attachmentService.upload(any(), eq(5L))).thenReturn(sample());

        mockMvc.perform(multipart("/api/attachments/upload").file(file).param("lessonId", "5"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("report.pdf"));
    }

    @Test
    @WithMockUser(roles = "TEACHER")
    void upload_teacher_returns201() throws Exception {
        when(attachmentService.upload(any(), eq(5L))).thenReturn(sample());

        mockMvc.perform(multipart("/api/attachments/upload").file(file).param("lessonId", "5"))
                .andExpect(status().isCreated());
    }

    @Test
    @WithMockUser(roles = "USER")
    void upload_user_returns403() throws Exception {
        mockMvc.perform(multipart("/api/attachments/upload").file(file).param("lessonId", "5"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithAnonymousUser
    void upload_anonymous_returns401() throws Exception {
        mockMvc.perform(multipart("/api/attachments/upload").file(file).param("lessonId", "5"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void upload_lessonNotFound_returns404() throws Exception {
        when(attachmentService.upload(any(), eq(99L)))
                .thenThrow(new ResourceNotFoundException("Lesson", 99L));

        mockMvc.perform(multipart("/api/attachments/upload").file(file).param("lessonId", "99"))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "USER")
    void download_user_returnsFile() throws Exception {
        when(attachmentService.download(eq(1L), any()))
                .thenReturn(new AttachmentDownload("report.pdf", new ByteArrayInputStream("data".getBytes())));

        mockMvc.perform(get("/api/attachments/1/download"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("report.pdf")))
                .andExpect(content().bytes("data".getBytes()));
    }

    @Test
    @WithAnonymousUser
    void download_anonymous_returns401() throws Exception {
        mockMvc.perform(get("/api/attachments/1/download"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void download_notFound_returns404() throws Exception {
        when(attachmentService.download(eq(7L), any()))
                .thenThrow(new ResourceNotFoundException("Attachment", 7L));

        mockMvc.perform(get("/api/attachments/7/download"))
                .andExpect(status().isNotFound());
    }
}