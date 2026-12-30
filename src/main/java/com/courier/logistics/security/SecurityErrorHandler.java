package com.courier.logistics.security;

import java.io.IOException;
import java.time.LocalDateTime;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import org.springframework.stereotype.Component;

@Component
public class SecurityErrorHandler
        implements AuthenticationEntryPoint, AccessDeniedHandler {

    // 1. Authentication Failure - 401

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception)
            throws IOException {

        String challenge = "Bearer";

        if (exception instanceof OAuth2AuthenticationException ex
                && "invalid_token".equals(ex.getError().getErrorCode())) {

            challenge = "Bearer error=\"invalid_token\"";
        }

        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, challenge);

        writeErrorResponse(
                response,
                HttpStatus.UNAUTHORIZED,
                "Authentication failed");
    }


    // 2. Access Denied - 403

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException exception)
            throws IOException {

        writeErrorResponse(
                response,
                HttpStatus.FORBIDDEN,
                "Access denied");
    }


    // 3. Login Rate Limit Exceeded - 429

    public void handleRateLimitExceeded(
            HttpServletResponse response,
            long retryAfterSeconds) throws IOException {

        if (response.isCommitted()) {
            return;
        }

        response.setHeader(
                HttpHeaders.RETRY_AFTER,
                Long.toString(retryAfterSeconds));

        writeErrorResponse(
                response,
                HttpStatus.TOO_MANY_REQUESTS,
                "Too many login requests. Try again later.");
    }


    // 4. Consistent JSON Error Response

    private void writeErrorResponse(
            HttpServletResponse response,
            HttpStatus status,
            String message) throws IOException {

        if (response.isCommitted()) {
            return;
        }

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");

        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader(HttpHeaders.PRAGMA, "no-cache");

        String body = """
                {
                    "timestamp": "%s",
                    "status": %d,
                    "error": "%s",
                    "message": "%s"
                }
                """.formatted(
                        LocalDateTime.now(),
                        status.value(),
                        status.getReasonPhrase(),
                        message);

        response.getWriter().write(body);
    }
}
