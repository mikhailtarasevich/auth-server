package com.tm.jsso.service;

import com.tm.jsso.dto.RegistrationDto;
import org.springframework.security.oauth2.core.user.OAuth2User;
import com.tm.jsso.dao.entity.UserEntity;
import com.tm.jsso.dto.AuthorizedUser;
import com.tm.jsso.type.AuthProvider;

import java.util.UUID;

public interface UserService {

    UserEntity save(OAuth2User userDto, AuthProvider provider);

    AuthorizedUser saveAndMap(OAuth2User userDto, AuthProvider provider);

    boolean existByEmail (String email);

    UserEntity saveAndActivateUser(RegistrationDto userDto);

    UserEntity saveUser(RegistrationDto userDto);

    UserEntity firstActivation(UUID userId, String password);

    UserEntity findByEmail(String email);

    void changePassword(String email, String newPassword);
}