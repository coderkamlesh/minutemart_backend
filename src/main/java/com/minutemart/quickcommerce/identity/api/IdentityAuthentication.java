package com.minutemart.quickcommerce.identity.api;

import java.util.Optional;

public interface IdentityAuthentication {

    /**
     * Resolves an opaque access token to an authenticated identity.
     *
     * @return the identity, or empty when the token is missing, expired, revoked, or no longer authorized
     */
    Optional<AuthenticatedIdentity> authenticateAccessToken(String accessToken);

    /**
     * Changes the password of the authenticated identity.
     *
     * @throws IdentityApiException with a stable identity error code when the change is rejected
     */
    void changePassword(ChangePasswordCommand command);
}
