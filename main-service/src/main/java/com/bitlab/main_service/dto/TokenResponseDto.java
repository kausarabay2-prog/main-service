package com.bitlab.main_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "JWT and Refresh Token  issued by Keycloak")
public class TokenResponseDto {
    @ToString.Exclude
    @Schema(description ="JWT access token (lives 5 minutes)" )
    private String accessToken;

    @ToString.Exclude
    @Schema(description = "Resresh Token (lives 168 hours)")
    private String refreshToken;

    @Schema(description = "Access token lifetime in seconds", example = "300")
    private long expiresIn;

    @Schema(description = "Refresh token lifetime in seconds", example = "604800")
    private long refreshExpiresIn;

    @Schema(example = "Bearer")
    private  String tokenType;


}
