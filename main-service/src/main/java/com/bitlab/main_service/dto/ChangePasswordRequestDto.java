package com.bitlab.main_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequestDto(
        @NotBlank(message = "currentPassword must not be blank") String currentPassword,
        @NotBlank(message = "newPassword must not be blank")
        @Size(min = 8, message = "newPassword must be at least 8 characters") String newPassword) {

    @Override
    public String toString() {
        return "ChangePasswordRequestDto[***]";
    }
}