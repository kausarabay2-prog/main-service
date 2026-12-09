package com.bitlab.main_service.client;

import com.bitlab.main_service.config.KeycloakAdminProperties;
import com.bitlab.main_service.config.KeycloakProperties;
import com.bitlab.main_service.dto.CreateUserRequestDto;
import com.bitlab.main_service.dto.KeycloackTokenResponse;
import com.bitlab.main_service.dto.UpdateProfileRequestDto;
import com.bitlab.main_service.exception.AuthServiceUnavailabeException;
import com.bitlab.main_service.exception.BadRequestException;
import com.bitlab.main_service.exception.UserAlreadyExistsException;
import com.bitlab.main_service.exception.UserNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Keycloak Admin REST API. Logs in as a service account (client_credentials) of lms-admin-client.
 */
@Slf4j
@Component
public class KeycloakAdminClient {

    private final RestClient rest;
    private final KeycloakProperties props;
    private final KeycloakAdminProperties adminProps;

    public KeycloakAdminClient(RestClient.Builder builder,
                               KeycloakProperties props,
                               KeycloakAdminProperties adminProps) {
        this.rest = builder.baseUrl(props.serverUrl()).build();
        this.props = props;
        this.adminProps = adminProps;
    }

    // ------------------------------------------------------------------ roles

    /** Finds realm roles by name; BadRequestException if one of them does not exist. */
    public List<KeycloakRole> getRealmRoles(Set<String> names) {
        String token = adminToken();
        return names.stream().map(name -> getRole(token, name)).toList();
    }

    public List<KeycloakRole> getUserRealmRoles(String userId) {
        String token = adminToken();
        try {
            return rest.get()
                    .uri("/admin/realms/{realm}/users/{id}/role-mappings/realm", props.realm(), userId)
                    .headers(h -> h.setBearerAuth(token))
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<KeycloakRole>>() {});
        } catch (HttpClientErrorException.NotFound e) {
            throw new UserNotFoundException(userId);
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    public void assignRealmRoles(String userId, List<KeycloakRole> roles) {
        String token = adminToken();
        try {
            rest.post()
                    .uri("/admin/realms/{realm}/users/{id}/role-mappings/realm", props.realm(), userId)
                    .headers(h -> h.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(roles)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    public void removeRealmRoles(String userId, List<KeycloakRole> roles) {
        String token = adminToken();
        try {
            rest.method(HttpMethod.DELETE)
                    .uri("/admin/realms/{realm}/users/{id}/role-mappings/realm", props.realm(), userId)
                    .headers(h -> h.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(roles)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    // ------------------------------------------------------------------ users

    /** Creates the user (password is not temporary) and returns the Keycloak id. */
    public String createUser(CreateUserRequestDto request) {
        String token = adminToken();
        Map<String, Object> body = Map.of(
                "username", request.username(),
                "email", request.email(),
                "firstName", Objects.toString(request.firstName(), ""),
                "lastName", Objects.toString(request.lastName(), ""),
                "enabled", true,
                "emailVerified", true,
                "credentials", List.of(Map.of(
                        "type", "password",
                        "value", request.password(),
                        "temporary", false)));
        try {
            URI location = rest.post()
                    .uri("/admin/realms/{realm}/users", props.realm())
                    .headers(h -> h.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity()
                    .getHeaders()
                    .getLocation();
            String path = Objects.requireNonNull(location).getPath();
            return path.substring(path.lastIndexOf('/') + 1);
        } catch (HttpClientErrorException.Conflict e) {
            throw new UserAlreadyExistsException(request.username());
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    public KeycloakUser getUser(String userId) {
        String token = adminToken();
        try {
            return rest.get()
                    .uri("/admin/realms/{realm}/users/{id}", props.realm(), userId)
                    .headers(h -> h.setBearerAuth(token))
                    .retrieve()
                    .body(KeycloakUser.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new UserNotFoundException(userId);
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    /**
     * Keycloak 24+ validates the whole user profile on PUT, so we read the current
     * representation, change only the three fields and send everything back.
     */
    public void updateUser(String userId, UpdateProfileRequestDto request) {
        String token = adminToken();
        try {
            Map<String, Object> current = rest.get()
                    .uri("/admin/realms/{realm}/users/{id}", props.realm(), userId)
                    .headers(h -> h.setBearerAuth(token))
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});
            Map<String, Object> body = new HashMap<>(Objects.requireNonNull(current));
            body.put("email", request.email());
            body.put("firstName", request.firstName());
            body.put("lastName", request.lastName());

            rest.put()
                    .uri("/admin/realms/{realm}/users/{id}", props.realm(), userId)
                    .headers(h -> h.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound e) {
            throw new UserNotFoundException(userId);
        } catch (HttpClientErrorException.Conflict e) {
            throw new UserAlreadyExistsException(request.email());
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    public void resetPassword(String userId, String newPassword) {
        String token = adminToken();
        try {
            rest.put()
                    .uri("/admin/realms/{realm}/users/{id}/reset-password", props.realm(), userId)
                    .headers(h -> h.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("type", "password", "value", newPassword, "temporary", false))
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound e) {
            throw new UserNotFoundException(userId);
        } catch (HttpClientErrorException.BadRequest e) {
            throw new BadRequestException("New password does not meet the password policy");
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    public void deleteUser(String userId) {
        String token = adminToken();
        try {
            rest.delete()
                    .uri("/admin/realms/{realm}/users/{id}", props.realm(), userId)
                    .headers(h -> h.setBearerAuth(token))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    // ---------------------------------------------------------------- helpers

    private KeycloakRole getRole(String token, String name) {
        try {
            return rest.get()
                    .uri("/admin/realms/{realm}/roles/{name}", props.realm(), name)
                    .headers(h -> h.setBearerAuth(token))
                    .retrieve()
                    .body(KeycloakRole.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new BadRequestException("Role not found: " + name);
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    private String adminToken() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", adminProps.clientId());
        form.add("client_secret", adminProps.clientSecret());
        try {
            KeycloackTokenResponse response = rest.post()
                    .uri("/realms/{realm}/protocol/openid-connect/token", props.realm())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(KeycloackTokenResponse.class);
            return Objects.requireNonNull(response).getAccessToken();
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    private AuthServiceUnavailabeException unavailable(RestClientException e) {
        log.error("Keycloak admin API call failed", e);
        return new AuthServiceUnavailabeException("User management service is unavailable", e);
    }
}