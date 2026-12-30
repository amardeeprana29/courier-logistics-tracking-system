package com.courier.logistics.security;

import java.util.Arrays;

import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;

import org.springframework.security.core.Authentication;

import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import org.springframework.stereotype.Component;

import com.courier.logistics.enums.UserRole;

@Component
public class BusinessAccessPolicy {

    // 1. Common Business Authorization

    public boolean permits(
            Authentication authentication,
            UserRole... allowedRoles) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal()
                        instanceof AccountPrincipal principal)
                || !principal.isEnabled()
                || principal.isPasswordChangeRequired()
                || principal.getRole() == null) {

            return false;
        }

        return Arrays.stream(allowedRoles)
                .anyMatch(role ->
                        role == principal.getRole());
    }

    // 2. Staff Authorization

    public boolean isStaff(Authentication authentication) {

        return permits(
                authentication,
                UserRole.ADMIN,
                UserRole.OPERATIONS_MANAGER);
    }

    // 3. Staff or Customer Authorization

    public boolean isStaffOrCustomer(
            Authentication authentication) {

        return permits(
                authentication,
                UserRole.ADMIN,
                UserRole.OPERATIONS_MANAGER,
                UserRole.CUSTOMER);
    }

    // 4. Staff or Delivery Agent Authorization

    public boolean isStaffOrDeliveryAgent(
            Authentication authentication) {

        return permits(
                authentication,
                UserRole.ADMIN,
                UserRole.OPERATIONS_MANAGER,
                UserRole.DELIVERY_AGENT);
    }

    // 5. All Business Roles

    public boolean isBusinessUser(
            Authentication authentication) {

        return permits(
                authentication,
                UserRole.ADMIN,
                UserRole.OPERATIONS_MANAGER,
                UserRole.CUSTOMER,
                UserRole.DELIVERY_AGENT);
    }

    // 6. Reusable HTTP Authorization Manager

    public AuthorizationManager<RequestAuthorizationContext>
            requireRoles(UserRole... allowedRoles) {

        UserRole[] roles = allowedRoles.clone();

        return (authentication, context) ->
                new AuthorizationDecision(
                        permits(authentication.get(), roles));
    }
}