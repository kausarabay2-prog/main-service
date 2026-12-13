package com.bitlab.main_service.controller;

import com.bitlab.main_service.config.SecurityConfig;
import com.bitlab.main_service.config.SecurityErrorHandler;
import com.bitlab.main_service.exception.BadRequestException;
import com.bitlab.main_service.service.FileService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayInputStream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FileController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class})
@WithMockUser(roles = "ADMIN")
class FileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JwtDecoder jwtDecoder;

    @MockBean
    private FileService fileService;

    private final MockMultipartFile pdf = new MockMultipartFile(
            "file", "report.pdf", MediaType.APPLICATION_PDF_VALUE, "hello".getBytes());

    @Test
    @DisplayName("POST /api/files returns 201 and the stored file name")
    void upload_asAdmin_returns201() throws Exception {
        when(fileService.upload(any())).thenReturn("1234.pdf");

        mockMvc.perform(multipart("/api/files").file(pdf))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileName").value("1234.pdf"));
    }

    @Test
    @DisplayName("POST /api/files returns 400 when the service rejects an empty file")
    void upload_emptyFile_returns400() throws Exception {
        when(fileService.upload(any())).thenThrow(new BadRequestException("File is empty"));

        mockMvc.perform(multipart("/api/files").file(pdf))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("File is empty"));
    }

    @Test
    @DisplayName("POST /api/files returns 400 when the file part is missing")
    void upload_withoutFilePart_returns400() throws Exception {
        mockMvc.perform(multipart("/api/files"))
                .andExpect(status().isBadRequest());

        verify(fileService, never()).upload(any());
    }

    @Test
    @DisplayName("GET /api/files/{fileName} returns 200 and the file content")
    void download_existing_returnsFile() throws Exception {
        when(fileService.download("1234.pdf"))
                .thenReturn(new ByteArrayInputStream("hello".getBytes()));

        mockMvc.perform(get("/api/files/1234.pdf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("1234.pdf")))
                .andExpect(content().string("hello"));
    }

    // ------------------------------------------------------- access (LT18)

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("POST /api/files returns 403 for a non-admin user")
    void upload_asUser_returns403() throws Exception {
        mockMvc.perform(multipart("/api/files").file(pdf))
                .andExpect(status().isForbidden());

        verify(fileService, never()).upload(any());
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("GET /api/files/{fileName} is allowed for any authenticated user")
    void download_asUser_returns200() throws Exception {
        when(fileService.download("1234.pdf"))
                .thenReturn(new ByteArrayInputStream("hello".getBytes()));

        mockMvc.perform(get("/api/files/1234.pdf"))
                .andExpect(status().isOk());
    }

    @Test
    @WithAnonymousUser
    @DisplayName("POST /api/files returns 401 without a token")
    void upload_withoutToken_returns401() throws Exception {
        mockMvc.perform(multipart("/api/files").file(pdf))
                .andExpect(status().isUnauthorized());

        verify(fileService, never()).upload(any());
    }

    @Test
    @WithAnonymousUser
    @DisplayName("GET /api/files/{fileName} returns 401 without a token")
    void download_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/files/1234.pdf"))
                .andExpect(status().isUnauthorized());

        verify(fileService, never()).download(any());
    }
}