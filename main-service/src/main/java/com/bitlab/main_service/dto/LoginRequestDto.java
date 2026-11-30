package com.bitlab.main_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Credential of a Keycloack user")
public class LoginRequestDto {
    @NotBlank(message = "username must not be blank")
    @Schema(example = "admin1")

    private String username;

    @ToString.Exclude
    @NotBlank(message = "password  must not be blank")
    @Schema(example = "password")

    private String password;
}
