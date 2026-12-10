package com.bitlab.main_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateChapterRequest(
        @NotBlank @Size(max = 255) String name,
        String description,
        @NotNull @Positive Integer order,
        @NotNull Long courseId) {}