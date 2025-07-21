package com.tm.jsso.configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tm.jsso.components.OTPStore;
import com.tm.jsso.components.RegistrationStore;
import com.tm.jsso.components.ResetPasswordStore;
import com.tm.jsso.components.impl.RedisOTPStore;
import com.tm.jsso.components.impl.RedisRegistrationStore;
import com.tm.jsso.components.impl.RedisResetPasswordStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import ru.dlabs71.library.email.DEmailSender;
import ru.dlabs71.library.email.property.SmtpProperties;

@Configuration
public class BeanConfig {

    @Bean
    @ConfigurationProperties(prefix = "d-email")
    public SmtpProperties smtpProperties() {
        return new SmtpProperties();
    }

    @Bean
    public OTPStore.Config otpStoreConfig(
        @Value("${otp-store.cookie-name:default-name}") String cookieName,
        @Value("${otp-store.cookie-domain:localhost}") String cookieDomain,
        @Value("${otp-store.cookie-max-age:180}") int cookieMaxAge
    ) {
        return new OTPStore.Config(cookieName, cookieDomain, cookieMaxAge);
    }

    @Bean
    public DEmailSender emailSender(SmtpProperties smtpProperties) {
        return DEmailSender.of(smtpProperties);
    }

    @Bean
    public OTPStore otpStore(OTPStore.Config otpStoreConfig, StringRedisTemplate redisTemplate) {
        return new RedisOTPStore(otpStoreConfig, redisTemplate);
    }

    @Bean
    public RegistrationStore registrationStore(
        OTPStore.Config otpStoreConfig,
        StringRedisTemplate redisTemplate,
        ObjectMapper objectMapper
    ) {
        return new RedisRegistrationStore(otpStoreConfig.cookieMaxAge(), redisTemplate, objectMapper);
    }

    @Bean
    public ResetPasswordStore resetPasswordStore(
        OTPStore.Config otpStoreConfig,
        StringRedisTemplate redisTemplate,
        ObjectMapper objectMapper
    ) {
        return new RedisResetPasswordStore(otpStoreConfig.cookieMaxAge(), redisTemplate, objectMapper);
    }

}
