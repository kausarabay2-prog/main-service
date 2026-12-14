package com.bitlab.main_service.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final SecurityErrorHandler securityErrorHandler;

    public SecurityConfig(SecurityErrorHandler securityErrorHandler) {
        this.securityErrorHandler = securityErrorHandler;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh").permitAll()

                        // users (LT13, LT14)
                        .requestMatchers(HttpMethod.POST, "/api/users").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/users/me", "/api/users/me/password").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/users/*/roles").hasRole("ADMIN")

                        // courses (LT15)
                        .requestMatchers(HttpMethod.POST,   "/api/courses").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT,    "/api/courses/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/courses/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET,    "/api/courses/**").authenticated()

                        // chapters (LT16)
                        .requestMatchers(HttpMethod.POST,   "/api/chapters").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT,    "/api/chapters/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/chapters/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET,    "/api/chapters/**").authenticated()

                        // attachments (LT19)
                        .requestMatchers(HttpMethod.POST, "/api/attachments/upload").hasAnyRole("ADMIN", "TEACHER")
                        .requestMatchers(HttpMethod.GET,  "/api/attachments/**").authenticated()

                        // lessons (LT17)
                        .requestMatchers(HttpMethod.POST,   "/api/lessons").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT,    "/api/lessons/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/lessons/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET,    "/api/lessons/**").authenticated()

                        // files (LT18)
                        .requestMatchers(HttpMethod.POST, "/api/files").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET,  "/api/files/**").authenticated()

                        // everything else under /api
                        .requestMatchers(HttpMethod.GET, "/api/**").authenticated()
                        .requestMatchers("/api/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(securityErrorHandler)
                        .accessDeniedHandler(securityErrorHandler))
                .oauth2ResourceServer(oauth2 -> oauth2
                        .authenticationEntryPoint(securityErrorHandler)
                        .accessDeniedHandler(securityErrorHandler)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakJwtConverter())));
        return http.build();
    }

    /**
     * Besides the signature, validates: expiry (exp/nbf), the issuer (iss) and the
     * authorized party (azp), so that only tokens issued by our Keycloak realm
     * to our client are accepted.
     */
    @Bean
    JwtDecoder jwtDecoder(
            @Value("${keycloak.jwk-set-uri:http://localhost:8081/realms/lms/protocol/openid-connect/certs}")
            String jwkSetUri,
            @Value("${keycloak.issuer-uri:http://localhost:8081/realms/lms}")
            String issuerUri,
            @Value("${keycloak.client-id:lms-main-service}")
            String clientId) {

        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();

        OAuth2TokenValidator<Jwt> azpValidator = jwt ->
                clientId.equals(jwt.getClaimAsString("azp"))
                        ? OAuth2TokenValidatorResult.success()
                        : OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "Invalid authorized party (azp)", null));

        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuerUri),
                azpValidator));
        return decoder;
    }

    // NOT a @Bean: Spring Boot cannot resolve the generic types of a lambda Converter bean
    private Converter<Jwt, AbstractAuthenticationToken> keycloakJwtConverter() {
        return jwt -> {
            Collection<GrantedAuthority> authorities = extractRealmRoles(jwt).stream()
                    .map(role -> new SimpleGrantedAuthority(role.startsWith("ROLE_") ? role : "ROLE_" + role))
                    .collect(Collectors.toList());
            String username = jwt.getClaimAsString("preferred_username");
            if (username == null) {
                username = jwt.getSubject();
            }
            User principal = new User(username, "N/A", authorities);
            return new UsernamePasswordAuthenticationToken(principal, jwt, authorities);
        };
    }

    @SuppressWarnings("unchecked")
    private List<String> extractRealmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaim("realm_access");
        if (realmAccess == null || realmAccess.get("roles") == null) {
            return List.of();
        }
        return (List<String>) realmAccess.get("roles");
    }
}