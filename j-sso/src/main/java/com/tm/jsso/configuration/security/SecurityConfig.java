package com.tm.jsso.configuration.security;

import com.tm.jsso.configuration.security.handler.CustomAuthenticationSuccessHandler;
import com.tm.jsso.service.CustomOAuth2UserService;
import com.tm.jsso.service.DefaultUserDetailService;
import jakarta.annotation.PostConstruct;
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
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;

/**
 * Собственная конфигурация безопасности модуля SSO
 */

@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
@Configuration(proxyBeanMethods = false)
@Slf4j
public class SecurityConfig {

    public static final String LOGIN_PAGE = "/client/auth/login";
    public static final String LOGIN_PROCESSING_URL = "/login";
    public static final String[] PERMIT_ALL_PATTERNS = {
            LOGIN_PAGE,
            "/error**",
            "/static/**",
            "/client/**",
            "/registration/**",
            "/reset-password/**"
    };

    private final CustomOAuth2UserService customOAuth2UserService;
    private final DefaultUserDetailService userDetailService;
    private final PasswordEncoder passwordEncoder;
    private final AuthorizationServerProperties authorizationServerProperties;

    private AuthenticationSuccessHandler oAuth2successHandler;
    private AuthenticationSuccessHandler loginRequestSuccessHandler;
    private AuthenticationFailureHandler failureHandler;

    @Bean
    public SecurityFilterChain defaultSecurityFilterChain(HttpSecurity http) throws Exception {

        SocialConfigurer socialConfigurer = new SocialConfigurer()
                .oAuth2UserService(customOAuth2UserService)
                .successHandler(oAuth2successHandler)
                .failureHandler(failureHandler);

        http.getSharedObject(AuthenticationManagerBuilder.class).
                userDetailsService(userDetailService)
                .passwordEncoder(passwordEncoder);

        http.with(socialConfigurer, customizer -> log.info("Applying SocialConfigurer with additional customizations"));

        return http.csrf(AbstractHttpConfigurer::disable)
                .oauth2Login(Customizer.withDefaults())
                .authorizeHttpRequests(authorize ->
                        authorize
                                .requestMatchers(PERMIT_ALL_PATTERNS).permitAll()
                                .anyRequest().authenticated()
                ).formLogin(configurer -> configurer.loginPage(LOGIN_PAGE)
                        .loginProcessingUrl(LOGIN_PROCESSING_URL)
                        .successHandler(loginRequestSuccessHandler)
                        .failureHandler(failureHandler))
                .build();
    }

    @PostConstruct
    private void init() {
        this.loginRequestSuccessHandler = new CustomAuthenticationSuccessHandler(
                authorizationServerProperties.getAuthenticationSuccessUrl(),
                authorizationServerProperties.getCustomHandlerHeaderName()
        );

        this.oAuth2successHandler = new SimpleUrlAuthenticationSuccessHandler(authorizationServerProperties.getAuthenticationSuccessUrl());

        this.failureHandler = new SimpleUrlAuthenticationFailureHandler();
    }

}
