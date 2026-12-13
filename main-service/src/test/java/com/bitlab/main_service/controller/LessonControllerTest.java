package com.bitlab.main_service.controller;

import com.bitlab.main_service.config.SecurityConfig;
import com.bitlab.main_service.config.SecurityErrorHandler;
import com.bitlab.main_service.dto.CreateLessonRequest;
import com.bitlab.main_service.dto.LessonDto;
import com.bitlab.main_service.exception.ResourceNotFoundException;
import com.bitlab.main_service.service.LessonService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LessonController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class})
@WithMockUser(roles = "ADMIN")
class LessonControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private JwtDecoder jwtDecoder;

    @MockBean
    private LessonService lessonService;

    private LessonDto lesson(Long id, String name, int order) {
        return LessonDto.builder().id(id).name(name).content("Content of " + name).order(order).chapterId(5L).build();
    }

    @Test
    @DisplayName("GET /api/lessons?chapterId= returns 200 and the lessons of the chapter")
    void getAllByChapter_returns200AndList() throws Exception {
        when(lessonService.getAllByChapter(5L)).thenReturn(List.of(
                lesson(1L, "Lecture for if-else conditions", 1),
                lesson(2L, "Practice for if-else conditions", 2)));

        mockMvc.perform(get("/api/lessons").param("chapterId", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name").value("Lecture for if-else conditions"))
                .andExpect(jsonPath("$[1].order").value(2))
                .andExpect(jsonPath("$[1].chapterId").value(5));
    }

    @Test
    @DisplayName("GET /api/lessons without chapterId returns 400")
    void getAllByChapter_withoutChapterId_returns400() throws Exception {
        mockMvc.perform(get("/api/lessons"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verify(lessonService, never()).getAllByChapter(anyLong());
    }

    @Test
    @DisplayName("GET /api/lessons?chapterId= returns 404 when the chapter does not exist")
    void getAllByChapter_missingChapter_returns404() throws Exception {
        when(lessonService.getAllByChapter(99L)).thenThrow(new ResourceNotFoundException("Chapter", 99L));

        mockMvc.perform(get("/api/lessons").param("chapterId", "99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Chapter with id 99 not found"));
    }

    @Test
    @DisplayName("GET /api/lessons/{id} returns 200 and the lesson with its content")
    void getById_existing_returns200() throws Exception {
        when(lessonService.getById(1L)).thenReturn(lesson(1L, "Lecture for if-else conditions", 1));

        mockMvc.perform(get("/api/lessons/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.content").value("Content of Lecture for if-else conditions"));
    }

    @Test
    @DisplayName("GET /api/lessons/{id} returns 404 when the lesson does not exist")
    void getById_missing_returns404() throws Exception {
        when(lessonService.getById(99L)).thenThrow(new ResourceNotFoundException("Lesson", 99L));

        mockMvc.perform(get("/api/lessons/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Lesson with id 99 not found"))
                .andExpect(jsonPath("$.path").value("/api/lessons/99"));
    }

    @Test
    @DisplayName("POST /api/lessons returns 201 and the created lesson")
    void create_validBody_returns201() throws Exception {
        when(lessonService.create(any(CreateLessonRequest.class)))
                .thenReturn(lesson(20L, "Lecture for Loops", 1));
        CreateLessonRequest request =
                new CreateLessonRequest("Lecture for Loops", "About loops", "Loops repeat code.", 1, 5L);

        mockMvc.perform(post("/api/lessons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(20))
                .andExpect(jsonPath("$.name").value("Lecture for Loops"))
                .andExpect(jsonPath("$.chapterId").value(5));
    }

    @Test
    @DisplayName("POST /api/lessons returns 400 with validation errors for a blank name and a wrong order")
    void create_invalidBody_returns400() throws Exception {
        CreateLessonRequest request = new CreateLessonRequest("", null, null, 0, 5L);

        mockMvc.perform(post("/api/lessons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.validationErrors.name").exists())
                .andExpect(jsonPath("$.validationErrors.order").exists());

        verify(lessonService, never()).create(any(CreateLessonRequest.class));
    }

    @Test
    @DisplayName("POST /api/lessons returns 400 when chapterId is missing")
    void create_withoutChapterId_returns400() throws Exception {
        CreateLessonRequest request = new CreateLessonRequest("Lecture for Loops", null, null, 1, null);

        mockMvc.perform(post("/api/lessons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.validationErrors.chapterId").exists());

        verify(lessonService, never()).create(any(CreateLessonRequest.class));
    }

    @Test
    @DisplayName("POST /api/lessons returns 404 when the chapter does not exist")
    void create_missingChapter_returns404() throws Exception {
        when(lessonService.create(any(CreateLessonRequest.class)))
                .thenThrow(new ResourceNotFoundException("Chapter", 99L));
        CreateLessonRequest request = new CreateLessonRequest("Lecture for Loops", null, null, 1, 99L);

        mockMvc.perform(post("/api/lessons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PUT /api/lessons/{id} returns 200 and the updated lesson")
    void update_existing_returns200() throws Exception {
        when(lessonService.update(eq(1L), any(LessonDto.class))).thenReturn(lesson(1L, "New name", 2));
        LessonDto request = LessonDto.builder().name("New name").order(2).build();

        mockMvc.perform(put("/api/lessons/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New name"));
    }

    @Test
    @DisplayName("PUT /api/lessons/{id} returns 404 when the lesson does not exist")
    void update_missing_returns404() throws Exception {
        when(lessonService.update(eq(99L), any(LessonDto.class)))
                .thenThrow(new ResourceNotFoundException("Lesson", 99L));
        LessonDto request = LessonDto.builder().name("New name").order(2).build();

        mockMvc.perform(put("/api/lessons/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /api/lessons/{id} returns 204")
    void delete_existing_returns204() throws Exception {
        mockMvc.perform(delete("/api/lessons/1"))
                .andExpect(status().isNoContent());

        verify(lessonService).delete(1L);
    }

    @Test
    @DisplayName("DELETE /api/lessons/{id} returns 404 when the lesson does not exist")
    void delete_missing_returns404() throws Exception {
        doThrow(new ResourceNotFoundException("Lesson", 99L)).when(lessonService).delete(99L);

        mockMvc.perform(delete("/api/lessons/99"))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------- access (LT17)

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("POST /api/lessons returns 403 for a non-admin user")
    void create_asUser_returns403() throws Exception {
        CreateLessonRequest request = new CreateLessonRequest("Lecture for Loops", null, null, 1, 5L);

        mockMvc.perform(post("/api/lessons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        verify(lessonService, never()).create(any(CreateLessonRequest.class));
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("PUT /api/lessons/{id} returns 403 for a non-admin user")
    void update_asUser_returns403() throws Exception {
        LessonDto request = LessonDto.builder().name("New name").order(2).build();

        mockMvc.perform(put("/api/lessons/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        verify(lessonService, never()).update(anyLong(), any(LessonDto.class));
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("DELETE /api/lessons/{id} returns 403 for a non-admin user")
    void delete_asUser_returns403() throws Exception {
        mockMvc.perform(delete("/api/lessons/1"))
                .andExpect(status().isForbidden());

        verify(lessonService, never()).delete(anyLong());
    }

    @Test
    @WithAnonymousUser
    @DisplayName("POST /api/lessons returns 401 without a token")
    void create_withoutToken_returns401() throws Exception {
        CreateLessonRequest request = new CreateLessonRequest("Lecture for Loops", null, null, 1, 5L);

        mockMvc.perform(post("/api/lessons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());

        verify(lessonService, never()).create(any(CreateLessonRequest.class));
    }
}