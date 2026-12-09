// dto/UpdateRolesRequestDto.java
package com.bitlab.main_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;

import java.util.Set;

public record UpdateRolesRequestDto(
        @Schema(example = "[\"ROLE_TEACHER\"]")
        @NotEmpty(message = "roles must not be empty")
        Set<@NotBlank @Pattern(regexp = "ROLE_[A-Z_]+", message =
                "role must look like ROLE_ADMIN") String> roles) {}