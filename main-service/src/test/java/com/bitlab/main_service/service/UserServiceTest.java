package com.bitlab.main_service.service;

import com.bitlab.main_service.client.KeycloakAdminClient;
import com.bitlab.main_service.client.KeycloakRole;
import com.bitlab.main_service.client.KeycloakUser;
import com.bitlab.main_service.dto.ChangePasswordRequestDto;
import com.bitlab.main_service.dto.CreateUserRequestDto;
import com.bitlab.main_service.dto.LoginRequestDto;
import com.bitlab.main_service.dto.UpdateProfileRequestDto;
import com.bitlab.main_service.dto.UserDto;
import com.bitlab.main_service.dto.UserProfileDto;
import com.bitlab.main_service.exception.AuthServiceUnavailabeException;
import com.bitlab.main_service.exception.BadRequestException;
import com.bitlab.main_service.exception.InvalidCredentailsExeption;
import com.bitlab.main_service.exception.UserAlreadyExistsException;
import com.bitlab.main_service.exception.UserNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private KeycloakAdminClient keycloak;

    @Mock
    private AuthService authService;

    @InjectMocks
    private UserService userService;

    private final CreateUserRequestDto request = new CreateUserRequestDto(
            "teacher1", "teacher1@lms.kz", "password123", "Ali", "Aliev", Set.of("ROLE_TEACHER"));

    private final List<KeycloakRole> roles = List.of(new KeycloakRole("role-1", "ROLE_TEACHER"));

    // ---------------------------------------------------------------- create

    @Test
    @DisplayName("create makes the user in Keycloak and assigns the roles")
    void create_validRequest_createsUserAndAssignsRoles() {
        when(keycloak.getRealmRoles(request.roles())).thenReturn(roles);
        when(keycloak.createUser(request)).thenReturn("user-1");

        UserDto result = userService.create(request);

        assertEquals("user-1", result.id());
        assertEquals("teacher1", result.username());
        assertEquals(Set.of("ROLE_TEACHER"), result.roles());
        verify(keycloak).assignRealmRoles("user-1", roles);
        verify(keycloak, never()).deleteUser(any());
    }

    @Test
    @DisplayName("create throws BadRequestException and creates nothing when a role does not exist")
    void create_unknownRole_createsNothing() {
        when(keycloak.getRealmRoles(request.roles())).thenThrow(new BadRequestException("Role not found: ROLE_TEACHER"));

        assertThrows(BadRequestException.class, () -> userService.create(request));

        verify(keycloak, never()).createUser(any());
    }

    @Test
    @DisplayName("create throws UserAlreadyExistsException and assigns no roles")
    void create_existingUser_assignsNothing() {
        when(keycloak.getRealmRoles(request.roles())).thenReturn(roles);
        when(keycloak.createUser(request)).thenThrow(new UserAlreadyExistsException("teacher1"));

        assertThrows(UserAlreadyExistsException.class, () -> userService.create(request));

        verify(keycloak, never()).assignRealmRoles(any(), any());
        verify(keycloak, never()).deleteUser(any());
    }

    @Test
    @DisplayName("create removes the new user when the roles cannot be assigned")
    void create_assignFails_removesUser() {
        when(keycloak.getRealmRoles(request.roles())).thenReturn(roles);
        when(keycloak.createUser(request)).thenReturn("user-1");
        doThrow(new AuthServiceUnavailabeException("down", new RuntimeException()))
                .when(keycloak).assignRealmRoles("user-1", roles);

        assertThrows(AuthServiceUnavailabeException.class, () -> userService.create(request));

        verify(keycloak).deleteUser("user-1");
    }

    // ---------------------------------------------------------- updateProfile

    @Test
    @DisplayName("updateProfile sends the new data to Keycloak and returns the profile")
    void updateProfile_updatesKeycloakUser() {
        UpdateProfileRequestDto dto = new UpdateProfileRequestDto("new@lms.kz", "Aru", "Aruova");

        UserProfileDto result = userService.updateProfile("user-1", "student1", dto);

        verify(keycloak).updateUser("user-1", dto);
        assertEquals("user-1", result.id());
        assertEquals("student1", result.username());
        assertEquals("new@lms.kz", result.email());
        assertEquals("Aru", result.firstName());
        assertEquals("Aruova", result.lastName());
    }

    @Test
    @DisplayName("updateProfile throws UserAlreadyExistsException when the email is taken")
    void updateProfile_emailTaken_throwsConflict() {
        UpdateProfileRequestDto dto = new UpdateProfileRequestDto("taken@lms.kz", "Aru", "Aruova");
        doThrow(new UserAlreadyExistsException("taken@lms.kz")).when(keycloak).updateUser("user-1", dto);

        assertThrows(UserAlreadyExistsException.class, () -> userService.updateProfile("user-1", "student1", dto));
    }

    // --------------------------------------------------------- changePassword

    @Test
    @DisplayName("changePassword resets the password when the current password is correct")
    void changePassword_correctCurrentPassword_resetsPassword() {
        userService.changePassword("user-1", "student1", new ChangePasswordRequestDto("old-pass-1", "new-pass-123"));

        verify(authService).login(any(LoginRequestDto.class));
        verify(keycloak).resetPassword("user-1", "new-pass-123");
    }

    @Test
    @DisplayName("changePassword throws BadRequestException and changes nothing when the current password is wrong")
    void changePassword_wrongCurrentPassword_throwsBadRequest() {
        when(authService.login(any(LoginRequestDto.class))).thenThrow(new InvalidCredentailsExeption("bad"));
        ChangePasswordRequestDto dto = new ChangePasswordRequestDto("wrong", "new-pass-123");

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> userService.changePassword("user-1", "student1", dto));

        assertEquals("Current password is incorrect", ex.getMessage());
        verify(keycloak, never()).resetPassword(any(), any());
    }

    // ------------------------------------------------------------ updateRoles

    @Test
    @DisplayName("updateRoles removes the old ROLE_* roles, adds the new ones and keeps the other roles")
    void updateRoles_replacesRoles() {
        KeycloakRole user = new KeycloakRole("r-user", "ROLE_USER");
        KeycloakRole teacher = new KeycloakRole("r-teacher", "ROLE_TEACHER");
        KeycloakRole defaults = new KeycloakRole("r-def", "default-roles-lms");
        when(keycloak.getUser("user-1")).thenReturn(new KeycloakUser("user-1", "student1", "s@lms.kz", "A", "B"));
        when(keycloak.getRealmRoles(Set.of("ROLE_TEACHER"))).thenReturn(List.of(teacher));
        when(keycloak.getUserRealmRoles("user-1")).thenReturn(List.of(user, defaults));

        UserDto result = userService.updateRoles("user-1", "admin-id", Set.of("ROLE_TEACHER"));

        verify(keycloak).removeRealmRoles("user-1", List.of(user));   // default-roles-lms is not touched
        verify(keycloak).assignRealmRoles("user-1", List.of(teacher));
        assertEquals("student1", result.username());
        assertEquals(Set.of("ROLE_TEACHER"), result.roles());
    }

    @Test
    @DisplayName("updateRoles changes nothing when the user already has exactly these roles")
    void updateRoles_sameRoles_changesNothing() {
        KeycloakRole teacher = new KeycloakRole("r-teacher", "ROLE_TEACHER");
        when(keycloak.getUser("user-1")).thenReturn(new KeycloakUser("user-1", "student1", "s@lms.kz", "A", "B"));
        when(keycloak.getRealmRoles(Set.of("ROLE_TEACHER"))).thenReturn(List.of(teacher));
        when(keycloak.getUserRealmRoles("user-1")).thenReturn(List.of(teacher));

        userService.updateRoles("user-1", "admin-id", Set.of("ROLE_TEACHER"));

        verify(keycloak, never()).removeRealmRoles(any(), any());
        verify(keycloak, never()).assignRealmRoles(any(), any());
    }

    @Test
    @DisplayName("updateRoles does not let an admin remove ROLE_ADMIN from himself")
    void updateRoles_adminRemovesOwnAdminRole_throwsBadRequest() {
        assertThrows(BadRequestException.class,
                () -> userService.updateRoles("admin-id", "admin-id", Set.of("ROLE_USER")));

        verifyNoInteractions(keycloak);
    }

    @Test
    @DisplayName("updateRoles throws UserNotFoundException when the user does not exist")
    void updateRoles_missingUser_throwsNotFound() {
        when(keycloak.getUser("missing")).thenThrow(new UserNotFoundException("missing"));

        assertThrows(UserNotFoundException.class,
                () -> userService.updateRoles("missing", "admin-id", Set.of("ROLE_USER")));

        verify(keycloak, never()).assignRealmRoles(any(), any());
    }

    @Test
    @DisplayName("updateRoles throws BadRequestException and changes nothing when a role does not exist")
    void updateRoles_unknownRole_changesNothing() {
        when(keycloak.getUser("user-1")).thenReturn(new KeycloakUser("user-1", "student1", "s@lms.kz", "A", "B"));
        when(keycloak.getRealmRoles(Set.of("ROLE_UNKNOWN"))).thenThrow(new BadRequestException("Role not found: ROLE_UNKNOWN"));

        assertThrows(BadRequestException.class,
                () -> userService.updateRoles("user-1", "admin-id", Set.of("ROLE_UNKNOWN")));

        verify(keycloak, never()).removeRealmRoles(any(), any());
        verify(keycloak, never()).assignRealmRoles(any(), any());
    }
}