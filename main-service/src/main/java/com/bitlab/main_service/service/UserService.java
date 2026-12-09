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
import com.bitlab.main_service.exception.BadRequestException;
import com.bitlab.main_service.exception.InvalidCredentailsExeption;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final KeycloakAdminClient keycloakAdminClient;
    private final AuthService authService;

    public UserDto create(CreateUserRequestDto requestDto) {
        log.info("Creating user: username={}, roles={}", requestDto.username(), requestDto.roles());
        // check the roles first so that an unknown role does not leave a half-created user
        List<KeycloakRole> roles = keycloakAdminClient.getRealmRoles(requestDto.roles());
        String id = keycloakAdminClient.createUser(requestDto);

        try {
            keycloakAdminClient.assignRealmRoles(id, roles);
        } catch (RuntimeException e) {
            log.warn("Could not assign roles, removing the user: id={}", id);
            try {
                keycloakAdminClient.deleteUser(id);
            } catch (RuntimeException rollbackError) {
                log.error("Rollback failed, user stays without roles: id={}", id, rollbackError);
            }
            throw e;
        }

        log.info("User created: id={}, username={}", id, requestDto.username());
        return new UserDto(id, requestDto.username(), requestDto.email(), requestDto.roles());
    }

    public UserProfileDto updateProfile(String userId, String username, UpdateProfileRequestDto request) {
        log.info("Updating profile: userId={}", userId);
        keycloakAdminClient.updateUser(userId, request);
        return new UserProfileDto(userId, username, request.email(), request.firstName(), request.lastName());
    }

    public void changePassword(String userId, String username, ChangePasswordRequestDto request) {
        log.info("Changing password: userId={}", userId);
        try {
            // proves that the caller knows the current password (a stolen token alone is not enough)
            authService.login(new LoginRequestDto(username, request.currentPassword()));
        } catch (InvalidCredentailsExeption e) {
            throw new BadRequestException("Current password is incorrect");
        }
        keycloakAdminClient.resetPassword(userId, request.newPassword());
        log.info("Password changed: userId={}", userId);
    }

    /** Replaces the ROLE_* roles of a user. Only admins reach this method (see SecurityConfig). */
    public UserDto updateRoles(String targetUserId, String callerUserId, Set<String> newRoles) {
        log.info("Updating roles: userId={}, roles={}", targetUserId, newRoles);
        if (targetUserId.equals(callerUserId) && !newRoles.contains("ROLE_ADMIN")) {
            throw new BadRequestException("You cannot remove ROLE_ADMIN from yourself");
        }
        KeycloakUser user = keycloakAdminClient.getUser(targetUserId);            // 404 if it does not exist
        List<KeycloakRole> wanted = keycloakAdminClient.getRealmRoles(newRoles);   // 400 if a role does not exist
        // default-roles-lms, offline_access etc. are not touched: only ROLE_* roles are managed
        List<KeycloakRole> current = keycloakAdminClient.getUserRealmRoles(targetUserId).stream()
                .filter(r -> r.name().startsWith("ROLE_"))
                .toList();

        List<KeycloakRole> toRemove = current.stream()
                .filter(r -> !newRoles.contains(r.name()))
                .toList();
        List<KeycloakRole> toAdd = wanted.stream()
                .filter(w -> current.stream().noneMatch(c -> c.name().equals(w.name())))
                .toList();

        if (!toRemove.isEmpty()) {
            keycloakAdminClient.removeRealmRoles(targetUserId, toRemove);
        }
        if (!toAdd.isEmpty()) {
            keycloakAdminClient.assignRealmRoles(targetUserId, toAdd);
        }
        log.info("Roles updated: userId={}", targetUserId);
        return new UserDto(user.id(), user.username(), user.email(), newRoles);
    }
}