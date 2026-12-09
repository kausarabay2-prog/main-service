package com.bitlab.main_service.controller;

import com.bitlab.main_service.dto.ChangePasswordRequestDto;
import com.bitlab.main_service.dto.CreateUserRequestDto;
import com.bitlab.main_service.dto.UpdateProfileRequestDto;
import com.bitlab.main_service.dto.UpdateRolesRequestDto;
import com.bitlab.main_service.dto.UserDto;
import com.bitlab.main_service.dto.UserProfileDto;
import com.bitlab.main_service.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "Create users, update own profile and password, assign roles (ROLE_ADMIN only)")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    private final UserService userService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a user in Keycloak and assign roles (ROLE_ADMIN only)")
    public UserDto create(@Valid @RequestBody CreateUserRequestDto request) {
        return userService.create(request);
    }

    @PutMapping("/me")
    @Operation(summary = "Update own profile (any authenticated user; roles cannot be changed here)")
    public UserProfileDto updateMe(Authentication authentication,
                                   @Valid @RequestBody UpdateProfileRequestDto request) {
        return userService.updateProfile(currentUserId(authentication), authentication.getName(), request);
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Change own password (any authenticated user)")
    public void changePassword(Authentication authentication,
                               @Valid @RequestBody ChangePasswordRequestDto request) {
        userService.changePassword(currentUserId(authentication), authentication.getName(), request);
    }

    @PutMapping("/{id}/roles")
    @Operation(summary = "Replace the roles of a user (ROLE_ADMIN only)")
    public UserDto updateRoles(@PathVariable String id,
                               @Valid @RequestBody UpdateRolesRequestDto request,
                               Authentication authentication) {
        return userService.updateRoles(id, currentUserId(authentication), request.roles());
    }

    /** Keycloak user id = the "sub" claim of the JWT (the converter in SecurityConfig keeps the Jwt as credentials). */
    private String currentUserId(Authentication authentication) {
        return ((Jwt) authentication.getCredentials()).getSubject();
    }
}