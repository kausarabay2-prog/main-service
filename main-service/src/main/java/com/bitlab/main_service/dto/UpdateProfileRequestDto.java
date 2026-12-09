package com.bitlab.main_service.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record UpdateProfileRequestDto(
        @NotBlank(message = "email must not be blank") @Email(message = "email is not valid") String email,
        @NotBlank(message = "firstName must not be blank") String firstName,
        @NotBlank(message = "lastName must not be blank") String lastName) {}