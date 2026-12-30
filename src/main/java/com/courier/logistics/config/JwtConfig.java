package com.courier.logistics.config;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {

    private final JwtProperties jwtProperties;

    public JwtConfig(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
    }

    // 1. Create JWT Signing Key

    private SecretKey createSigningKey() {

        byte[] keyBytes;

        try {

            keyBytes = Base64.getDecoder()
                    .decode(jwtProperties.getSecret());

        } catch (IllegalArgumentException ex) {

            throw new IllegalStateException(
                    "JWT secret must be valid Base64");
        }

        if (keyBytes.length != 32) {

            throw new IllegalStateException(
                    "JWT signing key must contain 32 bytes");
        }

        return new SecretKeySpec(
                keyBytes, "HmacSHA256");
    }

    // 2. JWT Encoder

    @Bean
    public JwtEncoder jwtEncoder() {

        return NimbusJwtEncoder
                .withSecretKey(createSigningKey())
                .algorithm(MacAlgorithm.HS256)
                .build();
    }

    // 3. JWT Decoder

    @Bean
    public JwtDecoder jwtDecoder() {

        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withSecretKey(createSigningKey())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<Jwt>(
                        new JwtTimestampValidator(Duration.ZERO),
                        new JwtIssuerValidator(
                                jwtProperties.getIssuer()),
                        this::validateRequiredClaims
                )
        );

        return decoder;
    }

    // 4. Required Claim Validation

    private OAuth2TokenValidatorResult
            validateRequiredClaims(Jwt jwt) {

        try {

            Instant now = Instant.now();

            Instant issuedAt = jwt.getIssuedAt();
            Instant notBefore = jwt.getNotBefore();
            Instant expiresAt = jwt.getExpiresAt();

            if (issuedAt == null
                    || notBefore == null
                    || expiresAt == null
                    || issuedAt.isAfter(now)
                    || !notBefore.equals(issuedAt)
                    || !expiresAt.isAfter(issuedAt)
                    || !expiresAt.isAfter(now)
                    || expiresAt.isAfter(
                            issuedAt.plusSeconds(
                                    jwtProperties
                                        .getAccessTokenExpirationSeconds()))) {

                return invalidToken();
            }

            if (!List.of(jwtProperties.getAudience())
                    .equals(jwt.getAudience())) {

                return invalidToken();
            }

            long accountId = Long.parseLong(
                    jwt.getSubject());

            if (accountId <= 0
                    || !Long.toString(accountId)
                            .equals(jwt.getSubject())) {

                return invalidToken();
            }

            if (jwt.getId() == null
                    || !UUID.fromString(jwt.getId())
                            .toString().equals(jwt.getId())) {

                return invalidToken();
            }

            Object tokenVersion = jwt.getClaims()
                    .get("token_version");

            if (!(tokenVersion instanceof Integer)
                    && !(tokenVersion instanceof Long)) {

                return invalidToken();
            }

            if (((Number) tokenVersion).longValue() < 0) {

                return invalidToken();
            }

            return OAuth2TokenValidatorResult.success();

        } catch (RuntimeException ex) {

            return invalidToken();
        }
    }

    // 5. Generic Validation Failure

    private OAuth2TokenValidatorResult invalidToken() {

        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error(
                        "invalid_token",
                        "Invalid access token",
                        null));
    }
}