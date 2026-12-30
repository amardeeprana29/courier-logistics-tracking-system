package com.courier.logistics.service;

import java.util.Locale;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import com.courier.logistics.dto.LoginRequest;
import com.courier.logistics.exception.InvalidAccountRequestException;
import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.security.PasswordPolicy;

@Service
public class AccountAuthenticationService {

    // 1. Dependencies

    private final AuthenticationManager authenticationManager;

    private final PasswordPolicy passwordPolicy;


    // 2. Constructor Injection

    public AccountAuthenticationService(
            AuthenticationManager authenticationManager,
            PasswordPolicy passwordPolicy) {

        this.authenticationManager = authenticationManager;
        this.passwordPolicy = passwordPolicy;
    }


    // 3. Authenticate Account

    public AccountPrincipal authenticate(LoginRequest request) {

        if (request == null) {

            throw authenticationFailure();
        }

        String email = normalizeEmail(request.getEmail());

        String password = request.getPassword();

        validateAuthenticationPassword(password);

        Authentication authentication =
                authenticationManager.authenticate(
                        UsernamePasswordAuthenticationToken
                                .unauthenticated(
                                        email,
                                        password));

        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal()
                        instanceof AccountPrincipal principal)) {

            throw authenticationFailure();
        }

        return principal;
    }


    // 4. Normalize Login Email

    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {

            throw authenticationFailure();
        }

        String normalizedEmail = email
                .trim()
                .toLowerCase(Locale.ROOT);

        if (normalizedEmail.length() > 150) {

            throw authenticationFailure();
        }

        return normalizedEmail;
    }


    // 5. Validate Authentication Password

    private void validateAuthenticationPassword(
            String password) {

        try {

            passwordPolicy.validateByteLength(password);

        } catch (InvalidAccountRequestException ex) {

            throw authenticationFailure();
        }
    }


    // 6. Generic Authentication Failure

    private BadCredentialsException authenticationFailure() {

        return new BadCredentialsException(
                "Authentication failed");
    }
}