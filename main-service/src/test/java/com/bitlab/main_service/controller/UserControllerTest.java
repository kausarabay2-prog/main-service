package com.bitlab.main_service.controller;

import com.bitlab.main_service.config.SecurityConfig;
import com.bitlab.main_service.config.SecurityErrorHandler;
import com.bitlab.main_service.dto.CreateUserRequestDto;
import com.bitlab.main_service.dto.UpdateProfileRequestDto;
import com.bitlab.main_service.dto.UserDto;
import com.bitlab.main_service.dto.UserProfileDto;
import com.bitlab.main_service.exception.BadRequestException;
import com.bitlab.main_service.exception.UserAlreadyExistsException;
import com.bitlab.main_service.exception.UserNotFoundException;
import com.bitlab.main_service.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, SecurityErrorHandler.class})
class UserControllerTest {

    private static final String PROFILE_JSON =
            "{\"email\":\"new@lms.kz\",\"firstName\":\"Aru\",\"lastName\":\"Aruova\"}";
    private static final String PASSWORD_JSON =
            "{\"currentPassword\":\"old-pass-1\",\"newPassword\":\"new-pass-123\"}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private JwtDecoder jwtDecoder;

    @MockBean
    private UserService userService;

    private CreateUserRequestDto validRequest() {
        return new CreateUserRequestDto("student2", "student2@lms.kz", "password123",
                "Aru", "Aruova", Set.of("ROLE_USER"));
    }

    // ------------------------------------------------------- POST /api/users

    @Test
    @DisplayName("POST /api/users without a token returns 401")
    void create_withoutToken_returns401() throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isUnauthorized());

        verify(userService, never()).create(any());
    }

    @Test
    @DisplayName("POST /api/users with a non-admin role returns 403")
    void create_asUser_returns403() throws Exception {
        mockMvc.perform(post("/api/users")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isForbidden());

        verify(userService, never()).create(any());
    }

    @Test
    @DisplayName("POST /api/users with the ADMIN role returns 201 and the created user")
    void create_asAdmin_returns201() throws Exception {
        when(userService.create(any(CreateUserRequestDto.class)))
                .thenReturn(new UserDto("id-1", "student2", "student2@lms.kz", Set.of("ROLE_USER")));

        mockMvc.perform(post("/api/users")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("id-1"))
                .andExpect(jsonPath("$.username").value("student2"))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_USER"));
    }

    @Test
    @DisplayName("POST /api/users returns 400 with validation errors for a bad body")
    void create_invalidBody_returns400() throws Exception {
        CreateUserRequestDto invalid = new CreateUserRequestDto("", "not-an-email", "123", null, null, Set.of());

        mockMvc.perform(post("/api/users")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.validationErrors.username").exists())
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.password").exists())
                .andExpect(jsonPath("$.validationErrors.roles").exists());

        verify(userService, never()).create(any());
    }

    @Test
    @DisplayName("POST /api/users returns 409 when the user already exists")
    void create_existingUser_returns409() throws Exception {
        when(userService.create(any(CreateUserRequestDto.class))).thenThrow(new UserAlreadyExistsException("student2"));

        mockMvc.perform(post("/api/users")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("User already exists: student2"));
    }

    @Test
    @DisplayName("POST /api/users returns 400 when a role does not exist in Keycloak")
    void create_unknownRole_returns400() throws Exception {
        when(userService.create(any(CreateUserRequestDto.class))).thenThrow(new BadRequestException("Role not found: ROLE_USER"));

        mockMvc.perform(post("/api/users")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Role not found: ROLE_USER"));
    }

    // -------------------------------------------------------- PUT /api/users/me

    @Test
    @DisplayName("PUT /api/users/me without a token returns 401")
    void updateMe_withoutToken_returns401() throws Exception {
        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PROFILE_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("PUT /api/users/me with the USER role returns 200 and uses the user id from the token")
    void updateMe_asUser_returns200() throws Exception {
        when(userService.updateProfile(eq("user-1"), any(), any(UpdateProfileRequestDto.class)))
                .thenReturn(new UserProfileDto("user-1", "student1", "new@lms.kz", "Aru", "Aruova"));

        mockMvc.perform(put("/api/users/me")
                        .with(jwt().jwt(j -> j.subject("user-1")).authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PROFILE_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("user-1"))
                .andExpect(jsonPath("$.email").value("new@lms.kz"))
                .andExpect(jsonPath("$.firstName").value("Aru"));
    }

    @Test
    @DisplayName("PUT /api/users/me ignores a roles field: a user cannot change his own roles")
    void updateMe_withRolesInBody_ignoresRoles() throws Exception {
        when(userService.updateProfile(any(), any(), any()))
                .thenReturn(new UserProfileDto("user-1", "student1", "new@lms.kz", "Aru", "Aruova"));
        String body = "{\"email\":\"new@lms.kz\",\"firstName\":\"Aru\",\"lastName\":\"Aruova\","
                + "\"roles\":[\"ROLE_ADMIN\"]}";

        mockMvc.perform(put("/api/users/me")
                        .with(jwt().jwt(j -> j.subject("user-1")).authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        verify(userService, never()).updateRoles(any(), any(), any());
    }

    @Test
    @DisplayName("PUT /api/users/me returns 400 with validation errors for a bad body")
    void updateMe_invalidBody_returns400() throws Exception {
        mockMvc.perform(put("/api/users/me")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bad\",\"firstName\":\"\",\"lastName\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.firstName").exists())
                .andExpect(jsonPath("$.validationErrors.lastName").exists());

        verify(userService, never()).updateProfile(any(), any(), any());
    }

    @Test
    @DisplayName("PUT /api/users/me returns 409 when the email is already used")
    void updateMe_emailTaken_returns409() throws Exception {
        when(userService.updateProfile(any(), any(), any()))
                .thenThrow(new UserAlreadyExistsException("new@lms.kz"));

        mockMvc.perform(put("/api/users/me")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PROFILE_JSON))
                .andExpect(status().isConflict());
    }

    // ------------------------------------------------- PUT /api/users/me/password

    @Test
    @DisplayName("PUT /api/users/me/password without a token returns 401")
    void changePassword_withoutToken_returns401() throws Exception {
        mockMvc.perform(put("/api/users/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PASSWORD_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("PUT /api/users/me/password with the USER role returns 204")
    void changePassword_asUser_returns204() throws Exception {
        mockMvc.perform(put("/api/users/me/password")
                        .with(jwt().jwt(j -> j.subject("user-1")).authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PASSWORD_JSON))
                .andExpect(status().isNoContent());

        verify(userService).changePassword(eq("user-1"), any(), any());
    }

    @Test
    @DisplayName("PUT /api/users/me/password returns 400 when the new password is too short")
    void changePassword_shortPassword_returns400() throws Exception {
        mockMvc.perform(put("/api/users/me/password")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"old-pass-1\",\"newPassword\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.newPassword").exists());

        verify(userService, never()).changePassword(any(), any(), any());
    }

    @Test
    @DisplayName("PUT /api/users/me/password returns 400 when the current password is wrong")
    void changePassword_wrongCurrentPassword_returns400() throws Exception {
        org.mockito.Mockito.doThrow(new BadRequestException("Current password is incorrect"))
                .when(userService).changePassword(any(), any(), any());

        mockMvc.perform(put("/api/users/me/password")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PASSWORD_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));
    }

    // ---------------------------------------------------- PUT /api/users/{id}/roles

    @Test
    @DisplayName("PUT /api/users/{id}/roles without a token returns 401")
    void updateRoles_withoutToken_returns401() throws Exception {
        mockMvc.perform(put("/api/users/user-2/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ROLE_ADMIN\"]}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("PUT /api/users/{id}/roles with a non-admin role returns 403")
    void updateRoles_asUser_returns403() throws Exception {
        mockMvc.perform(put("/api/users/user-2/roles")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ROLE_ADMIN\"]}"))
                .andExpect(status().isForbidden());

        verify(userService, never()).updateRoles(any(), any(), any());
    }

    @Test
    @DisplayName("PUT /api/users/{id}/roles with the ADMIN role returns 200 and the new roles")
    void updateRoles_asAdmin_returns200() throws Exception {
        when(userService.updateRoles(eq("user-2"), eq("admin-id"), any()))
                .thenReturn(new UserDto("user-2", "student1", "s@lms.kz", Set.of("ROLE_TEACHER")));

        mockMvc.perform(put("/api/users/user-2/roles")
                        .with(jwt().jwt(j -> j.subject("admin-id")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ROLE_TEACHER\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("user-2"))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_TEACHER"));
    }

    @Test
    @DisplayName("PUT /api/users/{id}/roles returns 400 with validation errors when roles are empty")
    void updateRoles_emptyRoles_returns400() throws Exception {
        mockMvc.perform(put("/api/users/user-2/roles")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.roles").exists());

        verify(userService, never()).updateRoles(any(), any(), any());
    }

    @Test
    @DisplayName("PUT /api/users/{id}/roles returns 404 when the user does not exist")
    void updateRoles_missingUser_returns404() throws Exception {
        when(userService.updateRoles(any(), any(), any())).thenThrow(new UserNotFoundException("missing"));

        mockMvc.perform(put("/api/users/missing/roles")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ROLE_USER\"]}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("User not found: missing"));
    }
}