package com.bitlab.main_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Refresh token received on login")
public class RefreshRequestDto {
    @ToString.Exclude
    @NotBlank(message = "refreshToken must not be blank")
    private String refreshToken;

}
