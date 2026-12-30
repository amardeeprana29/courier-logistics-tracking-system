package com.courier.logistics.security;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpMethod;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

// Registered only in the Spring Security filter chain.
// Do not annotate this filter with @Component.

public class LoginRateLimitFilter extends OncePerRequestFilter {

    private static final PathPatternRequestMatcher LOGIN_REQUEST =
            PathPatternRequestMatcher.pathPattern(
                    HttpMethod.POST, "/api/auth/login");

    private final LoginRateLimiter loginRateLimiter;
    private final SecurityErrorHandler securityErrorHandler;

    public LoginRateLimitFilter(
            LoginRateLimiter loginRateLimiter,
            SecurityErrorHandler securityErrorHandler) {

        this.loginRateLimiter = loginRateLimiter;
        this.securityErrorHandler = securityErrorHandler;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {

        return !LOGIN_REQUEST.matches(request);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        // Never trust arbitrary client-supplied forwarding headers.
        if (!loginRateLimiter.allowRequest(request.getRemoteAddr())) {

            securityErrorHandler.handleRateLimitExceeded(response, 60);

            return;
        }

        filterChain.doFilter(request, response);
    }
}
