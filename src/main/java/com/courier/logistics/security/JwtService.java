package com.courier.logistics.security;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;

import org.springframework.stereotype.Service;

import com.courier.logistics.config.JwtProperties;

@Service
public class JwtService {

    // 1. Dependencies

    private final JwtEncoder jwtEncoder;
    private final JwtDecoder jwtDecoder;
    private final JwtProperties jwtProperties;
    private final CustomUserDetailsService userDetailsService;

    // 2. Constructor Injection

    public JwtService(
            JwtEncoder jwtEncoder,
            JwtDecoder jwtDecoder,
            JwtProperties jwtProperties,
            CustomUserDetailsService userDetailsService) {

        this.jwtEncoder = jwtEncoder;
        this.jwtDecoder = jwtDecoder;
        this.jwtProperties = jwtProperties;
        this.userDetailsService = userDetailsService;
    }

    // 3. Generate Signed Access Token

    public Jwt generateAccessToken(
            AccountPrincipal principal) {

        if (principal == null
                || principal.getAccountId() == null
                || principal.getAccountId() <= 0
                || principal.getRole() == null
                || !principal.isEnabled()
                || principal.getTokenVersion() < 0) {

            throw authenticationFailure();
        }

        Instant issuedAt = Instant.now()
                .truncatedTo(ChronoUnit.SECONDS);

        Instant expiresAt = issuedAt.plusSeconds(
                jwtProperties
                    .getAccessTokenExpirationSeconds());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(jwtProperties.getIssuer())
                .subject(principal.getAccountId().toString())
                .audience(List.of(jwtProperties.getAudience()))
                .issuedAt(issuedAt)
                .notBefore(issuedAt)
                .expiresAt(expiresAt)
                .id(UUID.randomUUID().toString())
                .claim(
                        "token_version",
                        principal.getTokenVersion())
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .type("JWT")
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims));
    }

    // 4. Validate Access Token

    public AccountPrincipal validateAccessToken(
            String accessToken) {

        if (accessToken == null
                || accessToken.isBlank()) {

            throw authenticationFailure();
        }

        try {

            Jwt verifiedJwt =
                    jwtDecoder.decode(accessToken);

            return resolveVerifiedPrincipal(verifiedJwt);

        } catch (JwtException ex) {

            throw authenticationFailure();
        }
    }

    // 5. Resolve Principal from an Already Verified JWT
    // Only call after successful JWT decoding.

    public AccountPrincipal resolveVerifiedPrincipal(
            Jwt verifiedJwt) {

        if (verifiedJwt == null) {

            throw authenticationFailure();
        }

        Long accountId;

        try {

            accountId = Long.valueOf(
                    verifiedJwt.getSubject());

        } catch (NumberFormatException ex) {

            throw authenticationFailure();
        }

        Object versionClaim = verifiedJwt.getClaims()
                .get("token_version");

        if (!(versionClaim instanceof Integer)
                && !(versionClaim instanceof Long)) {

            throw authenticationFailure();
        }

        long tokenVersion =
                ((Number) versionClaim).longValue();

        if (accountId <= 0 || tokenVersion < 0) {

            throw authenticationFailure();
        }

        AccountPrincipal principal;

        try {

            principal = userDetailsService
                    .loadUserByAccountId(accountId);

        } catch (UsernameNotFoundException ex) {

            throw authenticationFailure();
        }

        // Reject revoked tokens.

        if (!principal.isEnabled()
                || principal.getTokenVersion()
                        != tokenVersion) {

            throw authenticationFailure();
        }

        return principal;
    }

    // 6. Generic Authentication Failure

    private BadCredentialsException authenticationFailure() {

        return new BadCredentialsException(
                "Authentication failed");
    }
}