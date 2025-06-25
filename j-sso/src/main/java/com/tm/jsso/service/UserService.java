package com.tm.jsso.service;

import org.springframework.security.oauth2.core.user.OAuth2User;
import com.tm.jsso.dao.entity.UserEntity;
import com.tm.jsso.dto.AuthorizedUser;
import com.tm.jsso.type.AuthProvider;

public interface UserService {

    UserEntity save(OAuth2User userDto, AuthProvider provider);

    AuthorizedUser saveAndMap(OAuth2User userDto, AuthProvider provider);

}