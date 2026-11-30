package com.bitlab.main_service.service;

import com.bitlab.main_service.config.KeycloakProperties;
import com.bitlab.main_service.dto.KeycloackTokenResponse;
import com.bitlab.main_service.dto.LoginRequestDto;
import com.bitlab.main_service.dto.RefreshRequestDto;
import com.bitlab.main_service.dto.TokenResponseDto;
import com.bitlab.main_service.exception.AuthServiceUnavailabeException;
import com.bitlab.main_service.exception.InvalidCredentailsExeption;
import com.bitlab.main_service.mapper.TokenMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;


@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final RestClient keycloakRestClient;
    private final KeycloakProperties props;
    private final TokenMapper tokenMapper;

    public TokenResponseDto login(LoginRequestDto dto) {
        log.info("Login attempt: username={}", dto.getUsername());
        MultiValueMap<String, String> form = baseForm("password");
        form.add("username", dto.getUsername());
        form.add("password", dto.getPassword());
        TokenResponseDto tokens = requestToken(form);
        log.info("Login successful: username={}", dto.getUsername());
        return tokens;
    }

    public TokenResponseDto refresh(RefreshRequestDto dto) {
        log.info("Refreshing tokens");
        MultiValueMap<String, String> form = baseForm("refresh_token");
        form.add("refresh_token", dto.getRefreshToken());
        return requestToken(form);
    }

    private MultiValueMap<String, String> baseForm(String grantType) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", grantType);
        form.add("client_id", props.clientId());
        if (props.clientSecret() != null && !props.clientSecret().isBlank()) {
            form.add("client_secret", props.clientSecret());
        }
        return form;
    }

    private TokenResponseDto requestToken(MultiValueMap<String, String> form) {
        try {
            KeycloackTokenResponse response = keycloakRestClient.post()
                    .uri("/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(KeycloackTokenResponse.class);
            return tokenMapper.toDto(response);
        } catch (HttpClientErrorException e) {
            // invalid_grant = wrong password / bad or expired refresh token
            if (e.getResponseBodyAsString().contains("invalid_grant")) {
                log.warn("Keycloak rejected credentials: {}", e.getStatusCode());
                throw new InvalidCredentailsExeption("Invalid username, password or refresh token");
            }
            // anything else (invalid_client, unauthorized_client...) is our configuration problem
            throw new AuthServiceUnavailabeException("Authentication service is misconfigured", e);
        } catch (RestClientException e) {
            throw new AuthServiceUnavailabeException("Authentication service is unavailable", e);
        }
    }
}