package com.tm.jsso.utils;

import com.tm.jsso.dto.AuthorizedUser;
import lombok.experimental.UtilityClass;
import org.hibernate.service.spi.ServiceException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@UtilityClass
public class SecurityUtils {

    public AuthorizedUser getAuthUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            throw new ServiceException("Authentication type not supported");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof AuthorizedUser authorizedUser) {
            return authorizedUser;
        }
        throw new ServiceException("Principal class = " + principal.getClass().getSimpleName() + " is not supported");
    }

}
