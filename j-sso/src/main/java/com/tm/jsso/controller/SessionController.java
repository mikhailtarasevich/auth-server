package com.tm.jsso.controller;

import com.tm.jsso.dto.AuthorizedUser;
import com.tm.jsso.dto.AuthorizedUserDto;
import com.tm.jsso.utils.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/security-session")
public class SessionController {

    @GetMapping("/user")
    public AuthorizedUserDto getCurrentUser() {
        AuthorizedUser authorizedUser = SecurityUtils.getAuthUser();
        return AuthorizedUserDto.build(authorizedUser);
    }

}
