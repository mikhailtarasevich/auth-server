package com.tm.config.security;

import com.tm.config.introspector.CustomSpringTokenIntrospection;
import com.tm.config.introspector.OAuth2ResourceOpaqueProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final MappingJackson2HttpMessageConverter messageConverter;
    private final OAuth2ResourceOpaqueProperties resourceProperties;

    private final String[] PERMIT_ALL_ENDPOINTS = new String[]{
            "/v3/api-docs",
            "/swagger-ui/**",
            "/v3/api-docs/swagger-config"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // выключаем поддержку сессий
        http.sessionManagement(configurer -> configurer.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(customizer -> customizer
                        .requestMatchers(PERMIT_ALL_ENDPOINTS).permitAll()
                        .anyRequest().authenticated());

        // подключаем поддержку OAuth2 Resource Server с Opaque Token
        http.oauth2ResourceServer(configurer -> {
            configurer.opaqueToken(customizer -> {
                customizer.introspector(CustomSpringTokenIntrospection
                        .withIntrospectionUri(resourceProperties.getIntrospectionUri())
                        .clientId(resourceProperties.getClientId())
                        .clientSecret(resourceProperties.getClientSecret())
                        .messageConverter(messageConverter)
                        .build());
            });
        });

        return http.build();
    }

}
