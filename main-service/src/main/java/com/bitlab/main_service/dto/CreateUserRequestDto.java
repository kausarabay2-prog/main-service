package com.bitlab.main_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

@Schema(description = "Request to create a Keycloak user (ROLE_ADMIN only)")
public record CreateUserRequestDto(
        @NotBlank(message = "username must not be blank") String username,
        @NotBlank(message = "email must not be blank") @Email(message = "email is not valid") String email,
        @NotBlank(message = "password must not be blank")
        @Size(min = 8, message = "password must be at least 8 characters") String password,
        @NotBlank(message = "firstName must not be blank") String firstName,
        @NotBlank(message = "lastName must not be blank") String lastName,
        @Schema(example = "[\"ROLE_USER\"]")
        @NotEmpty(message = "roles must not be empty")
        Set<@NotBlank @Pattern(regexp = "ROLE_[A-Z_]+", message = "role must look like ROLE_ADMIN") String> roles) {

    // the password must never get into the logs
    @Override
    public String toString() {
        return "CreateUserRequestDto[username=" + username + ", email=" + email + ", roles=" + roles + "]";
    }
}