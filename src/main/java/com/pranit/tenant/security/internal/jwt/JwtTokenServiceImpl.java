package com.pranit.tenant.security.internal.jwt;

import com.pranit.tenant.identity.api.PermissionName;
import com.pranit.tenant.identity.api.RoleName;
import com.pranit.tenant.security.api.JwtTokenService;
import com.pranit.tenant.security.api.ParsedToken;
import com.pranit.tenant.security.api.UserDetail;
import com.pranit.tenant.security.internal.properties.JwtProperties;
import com.pranit.tenant.shared.api.exception.TokenExpiredDomainException;
import com.pranit.tenant.shared.api.exception.UnauthorizedAccessException;
import com.pranit.tenant.tenancy.api.TenantContext;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * {@link JwtTokenService} implementation issuing and verifying RS256 JWT tokens backed
 * by {@link UserDetail} principals (supporting both tenant-scoped and platform-admin tokens).
 */
@Service
@RequiredArgsConstructor
public final class JwtTokenServiceImpl implements JwtTokenService {

    private static final String CLAIM_USER_ID = "uid";
    private static final String CLAIM_TENANT_ID = "tid";
    private static final String CLAIM_SCHEMA = "schema";
    private static final String CLAIM_EMAIL = "email";
    private static final String CLAIM_ROLES = "roles";
    private static final String CLAIM_PERMISSIONS = "permissions";
    private static final String CLAIM_TOKEN_TYPE = "tokenType";
    private static final String CLAIM_ISSUED_AT_MS = "iat_ms";

    private final JwtProperties properties;
    private final RsaKeyProvider keyProvider;

    @Override
    public String issueAccessToken(final UserDetail userDetail) {
        final Instant now = Instant.now();
        final Instant expiry = now.plusSeconds(properties.accessTokenTtlSeconds());
        final String jti = UUID.randomUUID().toString();

        final JwtBuilder builder = Jwts.builder()
                .id(jti)
                .subject(userDetail.getUsername())
                .issuer(properties.issuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .claim(CLAIM_ISSUED_AT_MS, now.toEpochMilli())
                .claim(CLAIM_USER_ID, userDetail.userId().toString())
                .claim(CLAIM_SCHEMA, resolveSchema(userDetail))
                .claim(CLAIM_ROLES, userDetail.roles().stream().map(Enum::name).collect(Collectors.toSet()))
                .claim(CLAIM_PERMISSIONS, userDetail.permissions().stream().map(Enum::name).collect(Collectors.toSet()))
                .claim(CLAIM_TOKEN_TYPE, ParsedToken.TYPE_ACCESS);
        if (userDetail.email() != null && !userDetail.email().isBlank()) builder.claim(CLAIM_EMAIL, userDetail.email());
        if (userDetail.tenantId() != null) builder.claim(CLAIM_TENANT_ID, userDetail.tenantId().toString());
        return builder.signWith(keyProvider.getPrivateKey()).compact();
    }

    @Override
    public String issueRefreshToken(final UserDetail userDetail, final String jti) {
        final Instant now = Instant.now();
        final Instant expiry = now.plusSeconds(properties.refreshTokenTtlSeconds());
        final JwtBuilder builder = Jwts.builder()
                .id(jti)
                .subject(userDetail.userId().toString())
                .issuer(properties.issuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .claim(CLAIM_ISSUED_AT_MS, now.toEpochMilli())
                .claim(CLAIM_SCHEMA, resolveSchema(userDetail))
                .claim(CLAIM_TOKEN_TYPE, ParsedToken.TYPE_REFRESH);
        if (userDetail.tenantId() != null) builder.claim(CLAIM_TENANT_ID, userDetail.tenantId().toString());
        return builder.signWith(keyProvider.getPrivateKey()).compact();
    }

    @Override
    public ParsedToken parseAndValidate(final String token) {
        final Claims claims = parseClaims(token);
        final String tokenType = claims.get(CLAIM_TOKEN_TYPE, String.class);
        final boolean access = ParsedToken.TYPE_ACCESS.equals(tokenType);
        final UUID userId = parseRequiredUuid(
                access ? claims.get(CLAIM_USER_ID, String.class) : claims.getSubject()
        );
        final String tenantRaw = claims.get(CLAIM_TENANT_ID, String.class);
        final UUID tenantId = (tenantRaw != null && !tenantRaw.isBlank()) ? parseRequiredUuid(tenantRaw) : null;
        final String schema = claims.get(CLAIM_SCHEMA, String.class);
        return ParsedToken.builder()
                .jti(claims.getId())
                .userId(userId)
                .tenantId(tenantId)
                .schemaName((schema == null || schema.isBlank()) ? TenantContext.PLATFORM_SCHEMA : schema)
                .username(access ? claims.getSubject() : null)
                .email(access ? claims.get(CLAIM_EMAIL, String.class) : null)
                .tokenType(tokenType)
                .issuedAt(resolveIssuedAt(claims))
                .expiresAt(claims.getExpiration() != null ? claims.getExpiration().toInstant() : null)
                .roles(extractRoles(claims))
                .permissions(extractPermissions(claims))
                .build();
    }

    @Override
    public long accessTokenTtlSeconds() {
        return properties.accessTokenTtlSeconds();
    }

    @Override
    public long refreshTokenTtlSeconds() {
        return properties.refreshTokenTtlSeconds();
    }

    private Claims parseClaims(final String token) {
        try {
            return Jwts.parser()
                    .verifyWith(keyProvider.getPublicKey())
                    .requireIssuer(properties.issuer())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (final ExpiredJwtException ex) {
            throw new TokenExpiredDomainException("JWT token has expired.");
        } catch (final JwtException | IllegalArgumentException ex) {
            throw new UnauthorizedAccessException("Invalid JWT token.");
        }
    }

    private UUID parseRequiredUuid(final String raw) {
        if (raw == null || raw.isBlank()) throw new UnauthorizedAccessException("JWT missing required UUID claim.");
        try {
            return UUID.fromString(raw);
        } catch (final IllegalArgumentException ex) {
            throw new UnauthorizedAccessException("Invalid UUID claim in JWT token.");
        }
    }

    private Instant resolveIssuedAt(final Claims claims) {
        final Number issuedAtMs = claims.get(CLAIM_ISSUED_AT_MS, Number.class);
        if (issuedAtMs != null) return Instant.ofEpochMilli(issuedAtMs.longValue());
        return claims.getIssuedAt() != null ? claims.getIssuedAt().toInstant() : null;
    }

    private Set<RoleName> extractRoles(final Claims claims) {
        final Collection<?> raw = claims.get(CLAIM_ROLES, Collection.class);
        if (raw == null || raw.isEmpty()) return Set.of();
        try {
            return raw.stream()
                    .map(Object::toString)
                    .map(RoleName::valueOf)
                    .collect(Collectors.toCollection(() -> EnumSet.noneOf(RoleName.class)));
        } catch (final IllegalArgumentException ex) {
            throw new UnauthorizedAccessException("Unrecognized role claim in JWT token.");
        }
    }

    private Set<PermissionName> extractPermissions(final Claims claims) {
        final Collection<?> raw = claims.get(CLAIM_PERMISSIONS, Collection.class);
        if (raw == null || raw.isEmpty()) return Set.of();
        try {
            return raw.stream()
                    .map(Object::toString)
                    .map(PermissionName::valueOf)
                    .collect(Collectors.toCollection(() -> EnumSet.noneOf(PermissionName.class)));
        } catch (final IllegalArgumentException ex) {
            throw new UnauthorizedAccessException("Unrecognized permission claim in JWT token.");
        }
    }

    private String resolveSchema(final UserDetail userDetail) {
        return (userDetail.schemaName() == null || userDetail.schemaName().isBlank())
                ? TenantContext.PLATFORM_SCHEMA : userDetail.schemaName();
    }
}
