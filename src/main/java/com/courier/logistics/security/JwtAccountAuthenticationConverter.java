package com.courier.logistics.security;

import org.springframework.core.convert.converter.Converter;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import org.springframework.stereotype.Component;

@Component
public class JwtAccountAuthenticationConverter
        implements Converter<Jwt, AbstractAuthenticationToken> {

    private final JwtService jwtService;

    public JwtAccountAuthenticationConverter(
            JwtService jwtService) {

        this.jwtService = jwtService;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {

        try {

            AccountPrincipal principal =
                    jwtService.resolveVerifiedPrincipal(jwt);

            return UsernamePasswordAuthenticationToken
                    .authenticated(
                            principal,
                            null,
                            principal.getAuthorities());

        } catch (BadCredentialsException ex) {

            throw new InvalidBearerTokenException(
                    "Invalid access token");
        }
    }
}