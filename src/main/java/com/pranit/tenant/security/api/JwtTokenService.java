package com.pranit.tenant.security.api;

/**
 * Public JWT issuance and validation contract exposed by {@code security::api}.
 */
public interface JwtTokenService {

    String issueAccessToken(UserDetail userDetail);

    String issueRefreshToken(UserDetail userDetail, String jti);

    ParsedToken parseAndValidate(String token);

    long accessTokenTtlSeconds();

    long refreshTokenTtlSeconds();
}
