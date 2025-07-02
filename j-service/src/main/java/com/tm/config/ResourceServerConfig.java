package com.tm.config;

import com.tm.config.introspector.CustomSpringTokenIntrospection;
import com.tm.config.introspector.OAuth2ResourceOpaqueProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.security.oauth2.resource.OAuth2ResourceServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class ResourceServerConfig {

    private final MappingJackson2HttpMessageConverter messageConverter;
    private final OAuth2ResourceOpaqueProperties resourceProperties;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // выключаем поддержку сессий
        http.sessionManagement(configurer -> configurer.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(customizer -> customizer.anyRequest().authenticated());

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
