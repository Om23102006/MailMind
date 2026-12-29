package com.mailmind.backend.security;

import com.mailmind.backend.exception.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

@Component
public class CurrentUserProvider {

    public static final String REQUEST_ATTRIBUTE = "MAILMIND_AUTHENTICATED_USER";

    public AuthenticatedUser requireCurrentUser(HttpServletRequest request) {
        Object attr = request.getAttribute(REQUEST_ATTRIBUTE);
        if (attr instanceof AuthenticatedUser user) {
            return user;
        }
        throw new UnauthorizedException("Authentication is required to access this resource");
    }
}
