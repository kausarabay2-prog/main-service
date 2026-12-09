package com.bitlab.main_service.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(
        {KeycloakProperties.class, KeycloakAdminProperties.class})
public class KeycloakClientConfig {

    @Bean
    public RestClient keycloakRestClient(KeycloakProperties props) {
        return RestClient.builder()
                .baseUrl(props.serverUrl() + "/realms/" + props.realm() + "/protocol/openid-connect")
                .build();
    }
}