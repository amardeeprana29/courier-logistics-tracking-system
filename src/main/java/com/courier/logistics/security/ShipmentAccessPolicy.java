package com.courier.logistics.security;

import java.util.Objects;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import com.courier.logistics.entity.Shipment;
import com.courier.logistics.enums.UserRole;
import com.courier.logistics.exception.ShipmentNotFoundException;

@Component
public class ShipmentAccessPolicy {

    // 1. Validate Business Principal

    public UserRole requireBusinessRole(
            AccountPrincipal principal) {

        if (principal == null
                || !principal.isEnabled()
                || principal.isPasswordChangeRequired()
                || principal.getRole() == null) {

            throw new AccessDeniedException("Access denied");
        }

        return principal.getRole();
    }


    // 2. Check Staff Role

    public boolean isStaff(AccountPrincipal principal) {

        UserRole role = requireBusinessRole(principal);

        return role == UserRole.ADMIN
                || role == UserRole.OPERATIONS_MANAGER;
    }


    // 3. Validate Shipment Ownership

    public void requireShipmentAccess(
            Shipment shipment,
            AccountPrincipal principal) {

        UserRole role = requireBusinessRole(principal);

        if (isStaff(principal)) {
            return;
        }

        boolean authorized = switch (role) {

            case CUSTOMER ->
                principal.getCustomerId() != null
                && shipment.getCustomer() != null
                && Objects.equals(
                        principal.getCustomerId(),
                        shipment.getCustomer().getId());

            case DELIVERY_AGENT ->
                principal.getDeliveryAgentId() != null
                && shipment.getDeliveryAgent() != null
                && Objects.equals(
                        principal.getDeliveryAgentId(),
                        shipment.getDeliveryAgent().getId());

            default -> false;
        };

        if (!authorized) {
            throw new ShipmentNotFoundException(
                    "Shipment not found");
        }
    }


    // 4. Validate Customer Shipment Scope

    public void requireCustomerScope(
            Long customerId,
            AccountPrincipal principal) {

        UserRole role = requireBusinessRole(principal);

        if (isStaff(principal)) {
            return;
        }

        if (role != UserRole.CUSTOMER) {
            throw new AccessDeniedException("Access denied");
        }

        if (principal.getCustomerId() == null
                || !Objects.equals(
                        principal.getCustomerId(),
                        customerId)) {

            throw new ShipmentNotFoundException(
                    "Shipment resource not found");
        }
    }


    // 5. Validate Delivery Agent Shipment Scope

    public void requireDeliveryAgentScope(
            Long agentId,
            AccountPrincipal principal) {

        UserRole role = requireBusinessRole(principal);

        if (isStaff(principal)) {
            return;
        }

        if (role != UserRole.DELIVERY_AGENT) {
            throw new AccessDeniedException("Access denied");
        }

        if (principal.getDeliveryAgentId() == null
                || !Objects.equals(
                        principal.getDeliveryAgentId(),
                        agentId)) {

            throw new ShipmentNotFoundException(
                    "Shipment resource not found");
        }
    }
}