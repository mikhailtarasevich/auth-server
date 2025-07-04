package com.tm.jsso.configuration.security;

import com.tm.jsso.service.CustomOAuth2UserService;
import com.tm.jsso.service.DefaultUserDetailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Собственная конфигурация безопасности модуля SSO
 */

@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
@Configuration(proxyBeanMethods = false)
@Slf4j
public class SecurityConfig {

    private final CustomOAuth2UserService customOAuth2UserService;
    private final DefaultUserDetailService userDetailService;
    private final PasswordEncoder passwordEncoder;

    private final String[] PERMIT_ALL_ENDPOINTS = new String[]{
            "/v3/api-docs",
            "/swagger-ui/**",
            "/v3/api-docs/swagger-config"
    };

    @Bean
    public SecurityFilterChain defaultSecurityFilterChain(HttpSecurity http) throws Exception {

        SocialConfigurer socialConfigurer = new SocialConfigurer()
                .oAuth2UserService(customOAuth2UserService);

        http.getSharedObject(AuthenticationManagerBuilder.class).
                userDetailsService(userDetailService)
                .passwordEncoder(passwordEncoder);

        http.with(socialConfigurer, customizer -> log.info("Applying SocialConfigurer with additional customizations"));

        return http.csrf(AbstractHttpConfigurer::disable)
                .oauth2Login(Customizer.withDefaults())
                .authorizeHttpRequests(authorize ->
                        authorize
                                .requestMatchers(PERMIT_ALL_ENDPOINTS).permitAll()
                                .anyRequest().authenticated()
                ).formLogin(Customizer.withDefaults())
                .build();
    }

}
