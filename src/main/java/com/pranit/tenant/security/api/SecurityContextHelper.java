package com.pranit.tenant.security.api;

import com.pranit.tenant.shared.api.exception.UnauthorizedAccessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * Public helper for accessing the authenticated {@link UserDetail} principal from {@link SecurityContextHolder}.
 */
public final class SecurityContextHelper {

    private SecurityContextHelper() {
    }

    /**
     * @return authenticated {@link UserDetail}
     * @throws UnauthorizedAccessException if no valid {@link UserDetail} is bound
     */
    public static UserDetail getCurrentUser() {
        return getCurrentUserOptional()
                .orElseThrow(() -> new UnauthorizedAccessException("Valid access token is required."));
    }

    /**
     * @return optional authenticated {@link UserDetail}
     */
    public static Optional<UserDetail> getCurrentUserOptional() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserDetail userDetail) {
            return Optional.of(userDetail);
        }
        return Optional.empty();
    }
}
