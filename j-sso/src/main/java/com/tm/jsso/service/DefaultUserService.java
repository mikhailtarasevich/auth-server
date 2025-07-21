package com.tm.jsso.service;


import com.tm.jsso.dao.repository.RoleRepository;
import com.tm.jsso.dto.RegistrationDto;
import com.tm.jsso.exception.RegistrationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import com.tm.jsso.dao.entity.UserEntity;
import com.tm.jsso.dao.repository.UserRepository;
import com.tm.jsso.dto.AuthorizedUser;
import com.tm.jsso.exception.AuthException;
import com.tm.jsso.mapper.AuthorizedUserMapper;
import com.tm.jsso.type.AuthErrorCode;
import com.tm.jsso.type.AuthProvider;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class DefaultUserService implements UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public UserEntity save(OAuth2User userDto, AuthProvider provider) {
        return switch (provider) {
            case GITHUB -> this.saveUserFromGithub(userDto);
            case GOOGLE -> this.saveUserFromGoogle(userDto);
            case YANDEX -> this.saveUserFromYandex(userDto);
        };
    }

    @Override
    @Transactional
    public AuthorizedUser saveAndMap(OAuth2User userDto, AuthProvider provider) {
        UserEntity entity = this.save(userDto, provider);
        return AuthorizedUserMapper.map(entity, provider);
    }

    @Override
    public boolean existByEmail(String email) {
        return Objects.nonNull(userRepository.findByEmail(email));
    }

    /**
     * Создать пользователя и сразу активировать
     */
    @Override
    @Transactional
    public UserEntity saveAndActivateUser(RegistrationDto userDto) {
        UserEntity user = this.saveUser(userDto);
        user = this.firstActivation(user.getId(), userDto.getPassword());
        return user;
    }

    /**
     * Активация пользователя
     *
     * @param userId   уникальный идентификатор пользователя
     * @param password пароль пользователя
     */
    @Override
    @Transactional
    public UserEntity firstActivation(UUID userId, String password) {
        Optional<UserEntity> userEntityOptional = this.userRepository.findById(userId);
        if (userEntityOptional.isEmpty()) {
            throw new RegistrationException("$user.not.found");
        }
        UserEntity userEntity = userEntityOptional.get();
        userEntity.setPasswordHash(passwordEncoder.encode(password));
        userEntity.setActive(true);
        return userRepository.save(userEntity);
    }

    /**
     * Находит пользователя на основе переданного email
     *
     * @param email
     * @return
     */
    @Override
    public UserEntity findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    /**
     * Сменить пароль у пользователя с указанным email
     */
    @Override
    public void changePassword(String email, String password) {
        UserEntity user = this.userRepository.findByEmail(email);
        if (user == null) {
            throw new RegistrationException("$user.not.found");
        }
        user.setPasswordHash(passwordEncoder.encode(password));
        userRepository.save(user);
    }

    /**
     * Создание пользователя на основе регистрационных данных. Пользователь будет не активирован.
     *
     * @param userDto данные указанные при регистрации
     */
    @Override
    @Transactional
    public UserEntity saveUser(RegistrationDto userDto) {
        this.validateRegistrationDto(userDto);
        UserEntity user = new UserEntity();
        user.setEmail(userDto.getEmail());
        user.setFirstName(userDto.getFirstName());
        user.setLastName(userDto.getSecondName());
        user.setMiddleName(userDto.getMiddleName());
        user.setBirthday(userDto.getBirthday());
        user.setActive(false);
        user.getRoles().add(roleRepository.getDefaultRole());
        return userRepository.save(user);
    }

    /**
     * Валидация регистрационных данных
     */
    private void validateRegistrationDto(RegistrationDto dto) {
        if (dto.getEmail() == null) {
            throw new RegistrationException("$validation.email");
        }
        if (dto.getFirstName() == null) {
            throw new RegistrationException("$validation.firstname");
        }
        if (dto.getSecondName() == null) {
            throw new RegistrationException("$validation.lastname");
        }
        if (dto.getPassword() == null) {
            throw new RegistrationException("$validation.password");
        }

        UserEntity user = this.userRepository.findByEmail(dto.getEmail());
        if (user != null) {
            throw new RegistrationException("$account.already.exist");
        }
    }

    private UserEntity saveUserFromGithub(OAuth2User userDto) {
        String email = getEmailByAttribute(userDto, "email");
        UserEntity user = this.getEntityByEmail(email);

        if (userDto.getAttribute("name") != null) {
            String[] splitted = ((String) userDto.getAttribute("name")).split(" ");
            user.setFirstName(splitted[0]);
            if (splitted.length > 1) {
                user.setLastName(splitted[1]);
            }
            if (splitted.length > 2) {
                user.setMiddleName(splitted[2]);
            }
        } else {
            user.setFirstName(userDto.getAttribute("login"));
            user.setLastName(userDto.getAttribute("login"));
        }

        if (userDto.getAttribute("avatar_url") != null) {
            user.setAvatarUrl(userDto.getAttribute("avatar_url"));
        }
        return userRepository.save(user);
    }

    private UserEntity saveUserFromGoogle(OAuth2User userDto) {
        String email = getEmailByAttribute(userDto, "email");

        UserEntity user = this.getEntityByEmail(email);

        if (userDto.getAttribute("given_name") != null) {
            user.setFirstName(userDto.getAttribute("given_name"));
        }

        if (userDto.getAttribute("family_name") != null) {
            user.setLastName(userDto.getAttribute("family_name"));
        }

        if (userDto.getAttribute("picture") != null) {
            user.setAvatarUrl(userDto.getAttribute("picture"));
        }

        return userRepository.save(user);
    }

    private UserEntity saveUserFromYandex(OAuth2User userDto) {
        String email = getEmailByAttribute(userDto, "default_email");

        UserEntity user = this.getEntityByEmail(email);

        if (userDto.getAttribute("first_name") != null) {
            user.setFirstName(userDto.getAttribute("first_name"));
        }

        if (userDto.getAttribute("last_name") != null) {
            user.setLastName(userDto.getAttribute("last_name"));
        }

        if (userDto.getAttribute("default_avatar_id") != null) {
            user.setAvatarUrl(userDto.getAttribute("default_avatar_id"));
        }
        if (userDto.getAttribute("birthday") != null) {
            try {
            user.setBirthday(LocalDate.parse(userDto.getAttribute("birthday"), DateTimeFormatter.ISO_LOCAL_DATE));
            } catch (DateTimeParseException e) {
                log.debug("Problem with parsing birthdate from Yandex");
            }
        }

        return userRepository.save(user);
    }

    private String getEmailByAttribute(OAuth2User oAuth2User, String attrName) {
        String email = oAuth2User.getAttribute(attrName);
        if (email == null) {
            throw new AuthException(AuthErrorCode.EMAIL_IS_EMPTY);
        }
        return email;
    }

    private UserEntity getEntityByEmail(String email) {
        if (email == null) {
            throw new AuthException(AuthErrorCode.EMAIL_IS_EMPTY);
        }
        UserEntity user = this.userRepository.findByEmail(email);
        if (user == null) {
            user = new UserEntity();
            user.setEmail(email);
            user.setActive(true);
            // добавляем роль по умолчанию
            user.setRoles(List.of(roleRepository.getDefaultRole()));
        }
        return user;
    }

}
