package com.courier.logistics.security;

import java.util.Objects;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.courier.logistics.entity.UserAccount;
import com.courier.logistics.enums.UserRole;

import com.courier.logistics.exception.AccountConflictException;
import com.courier.logistics.exception.IdNotFoundException;

import com.courier.logistics.repository.SecurityLockRepository;
import com.courier.logistics.repository.UserAccountRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class BusinessProfileSecurityService {

    private final SecurityLockRepository securityLockRepository;

    private final UserAccountRepository userAccountRepository;

    public enum AccessMode {
        STAFF,
        SELF
    }

    // 1. Authorize Customer Profile Access

    public AccessMode authorizeCustomer(
            Long customerId,
            AccountPrincipal principal) {

        validateBusinessPrincipal(principal);

        if (isStaff(principal)) {
            return AccessMode.STAFF;
        }

        if (principal.getRole() != UserRole.CUSTOMER) {

            throw new AccessDeniedException("Access denied");
        }

        if (customerId == null
                || !Objects.equals(
                        principal.getCustomerId(),
                        customerId)) {

            throw new IdNotFoundException(
                    "Customer not found");
        }

        return AccessMode.SELF;
    }

    // 2. Authorize Delivery Agent Profile Access

    public AccessMode authorizeDeliveryAgent(
            Long agentId,
            AccountPrincipal principal) {

        validateBusinessPrincipal(principal);

        if (isStaff(principal)) {
            return AccessMode.STAFF;
        }

        if (principal.getRole() != UserRole.DELIVERY_AGENT) {

            throw new AccessDeniedException("Access denied");
        }

        if (agentId == null
                || !Objects.equals(
                        principal.getDeliveryAgentId(),
                        agentId)) {

            throw new IdNotFoundException(
                    "Delivery agent not found");
        }

        return AccessMode.SELF;
    }

    // 3. Acquire Account Lifecycle Lock
    // Must be called before acquiring the business-profile lock.

    @Transactional(propagation = Propagation.MANDATORY)
    public void lockAccountManagement() {

        securityLockRepository.lockAccountManagement();
    }

    // 4. Revalidate Account Inside Self-Service Transaction

    @Transactional(propagation = Propagation.MANDATORY)
    public void validateLockedSelfAccount(
            AccountPrincipal principal) {

        validateBusinessPrincipal(principal);

        UserAccount account = userAccountRepository
                .findByIdForUpdate(principal.getAccountId())
                .orElseThrow(this::authenticationFailure);

        if (!account.isActive()
                || !account.isRoleAssociationValid()
                || account.getRole() != principal.getRole()
                || account.getTokenVersion()
                        != principal.getTokenVersion()) {

            throw authenticationFailure();
        }

        if (account.isPasswordChangeRequired()) {

            throw new AccessDeniedException("Access denied");
        }

        switch (account.getRole()) {

            case CUSTOMER -> {

                if (!Objects.equals(
                        account.getCustomer().getId(),
                        principal.getCustomerId())) {

                    throw authenticationFailure();
                }
            }

            case DELIVERY_AGENT -> {

                if (!Objects.equals(
                        account.getDeliveryAgent().getId(),
                        principal.getDeliveryAgentId())) {

                    throw authenticationFailure();
                }
            }

            default ->
                    throw new AccessDeniedException(
                            "Access denied");
        }
    }

    // 5. Revoke Linked Customer Account
    // Caller must already hold the lifecycle lock.

    @Transactional(propagation = Propagation.MANDATORY)
    public void revokeCustomerAccount(Long customerId) {

        userAccountRepository
                .findByCustomerIdForUpdate(customerId)
                .ifPresent(this::revokeAccount);
    }

    // 6. Revoke Linked Delivery Agent Account
    // Caller must already hold the lifecycle lock.

    @Transactional(propagation = Propagation.MANDATORY)
    public void revokeDeliveryAgentAccount(Long agentId) {

        userAccountRepository
                .findByDeliveryAgentIdForUpdate(agentId)
                .ifPresent(this::revokeAccount);
    }

    // 7. Revoke Account and Existing Tokens

    private void revokeAccount(UserAccount account) {

        if (account.getTokenVersion() == Long.MAX_VALUE) {

            throw new AccountConflictException(
                    "Account token version limit reached");
        }

        account.setActive(false);

        account.setTokenVersion(
                account.getTokenVersion() + 1);

        userAccountRepository.saveAndFlush(account);
    }

    // 8. Validate Business Principal

    private void validateBusinessPrincipal(
            AccountPrincipal principal) {

        if (principal == null
                || principal.getAccountId() == null
                || principal.getAccountId() <= 0
                || principal.getRole() == null
                || !principal.isEnabled()) {

            throw authenticationFailure();
        }

        if (principal.isPasswordChangeRequired()) {

            throw new AccessDeniedException("Access denied");
        }
    }

    // 9. Staff Verification

    private boolean isStaff(AccountPrincipal principal) {

        return principal.getRole() == UserRole.ADMIN
                || principal.getRole()
                        == UserRole.OPERATIONS_MANAGER;
    }

    // 10. Generic Authentication Failure

    private BadCredentialsException authenticationFailure() {

        return new BadCredentialsException(
                "Authentication failed");
    }
}