package com.tm.jsso.mapper;

import lombok.experimental.UtilityClass;
import com.tm.jsso.dao.entity.UserEntity;
import com.tm.jsso.dto.AuthorizedUser;
import com.tm.jsso.type.AuthProvider;

import java.util.Collections;

@UtilityClass
public class AuthorizedUserMapper {

    public AuthorizedUser map(UserEntity entity, AuthProvider provider) {
        return AuthorizedUser.builder(entity.getEmail(), entity.getPasswordHash(), Collections.emptyList())
                .id(entity.getId())
                .firstName(entity.getFirstName())
                .secondName(entity.getSecondName())
                .middleName(entity.getMiddleName())
                .birthday(entity.getBirthday())
                .avatarUrl(entity.getAvatarUrl())
                .build();
    }

}
