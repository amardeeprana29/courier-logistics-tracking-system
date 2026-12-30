
package com.courier.logistics.service;

import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.courier.logistics.dto.AccountPasswordResetRequest;
import com.courier.logistics.dto.ChangePasswordRequest;
import com.courier.logistics.dto.AuthenticatedUserResponse;
import com.courier.logistics.dto.AccountCreateRequest;
import com.courier.logistics.dto.AccountResponse;
import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.entity.Customer;
import com.courier.logistics.entity.DeliveryAgent;
import com.courier.logistics.entity.UserAccount;
import com.courier.logistics.enums.UserRole;
import com.courier.logistics.exception.AccountConflictException;
import com.courier.logistics.exception.AccountNotFoundException;
import com.courier.logistics.exception.InvalidAccountRequestException;
import com.courier.logistics.repository.CustomerRepository;
import com.courier.logistics.repository.DeliveryAgentRepository;
import com.courier.logistics.repository.SecurityLockRepository;
import com.courier.logistics.repository.UserAccountRepository;
import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.security.PasswordPolicy;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AccountManagementService {

    private final UserAccountRepository userAccountRepository;
    private final CustomerRepository customerRepository;
    private final DeliveryAgentRepository deliveryAgentRepository;
    private final SecurityLockRepository securityLockRepository;
    private final PasswordPolicy passwordPolicy;


    private static final int MAX_PAGE_SIZE = 100;

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of(
                    "id",
                    "email",
                    "role",
                    "active",
                    "createdAt",
                    "updatedAt"
            );


    // =====================================================
    // 1. Create Account
    // =====================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<AccountResponse> createAccount(
            AccountCreateRequest request,
            AccountPrincipal principal) {

        securityLockRepository.lockAccountManagement();

        validateAdministrator(principal);

        if (request == null) {
            throw new InvalidAccountRequestException(
                    "Account request is required");
        }

        String email = normalizeEmail(request.getEmail());

        validateRoleAssociation(
                request.getRole(),
                request.getCustomerId(),
                request.getDeliveryAgentId());

        passwordPolicy.validateNewPassword(
                request.getPassword(),
                request.getConfirmPassword());

        validateDuplicateEmail(email);

        UserAccount account = new UserAccount();

        account.setEmail(email);
        account.setRole(request.getRole());

        associateProfile(account, request);

        account.setPasswordHash(
                passwordPolicy.encodePassword(
                        request.getPassword()));

        account.setActive(true);
        account.setPasswordChangeRequired(true);
        account.setTokenVersion(0L);

        UserAccount savedAccount =
                userAccountRepository.saveAndFlush(account);

        return buildResponse(
                HttpStatus.CREATED,
                "Account created successfully",
                convertToResponse(savedAccount));
    }


    // =====================================================
    // 2. Get Account By ID
    // =====================================================

    @Transactional(readOnly = true)
    public ResponseStructure<AccountResponse> getAccountById(
            Long id,
            AccountPrincipal principal) {

        validateAdministratorForRead(principal);

        UserAccount account = findAccountById(id);

        return buildResponse(
                HttpStatus.OK,
                "Account retrieved successfully",
                convertToResponse(account));
    }


    // =====================================================
    // 3. Get Accounts With Pagination and Sorting
    // =====================================================

    @Transactional(readOnly = true)
    public ResponseStructure<Page<AccountResponse>> getAllAccounts(
            int pageNumber,
            int pageSize,
            String sortBy,
            String direction,
            AccountPrincipal principal) {

        validateAdministratorForRead(principal);

        validatePagination(pageNumber, pageSize);

        Sort sort = resolveSort(sortBy, direction);

        Page<UserAccount> accounts =
                userAccountRepository.findAll(
                        PageRequest.of(
                                pageNumber,
                                pageSize,
                                sort));

        Page<AccountResponse> responsePage =
                accounts.map(this::convertToResponse);

        return buildResponse(
                HttpStatus.OK,
                "Accounts retrieved successfully",
                responsePage);
    }


    // =====================================================
    // 4. Activate Account
    // =====================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<AccountResponse> activateAccount(
            Long id,
            AccountPrincipal principal) {

        securityLockRepository.lockAccountManagement();

        validateAdministrator(principal);

        UserAccount existingAccount = findAccountById(id);

        validateAndLockLinkedProfile(existingAccount);

        UserAccount account = lockAccountById(id);

        if (account.isActive()) {
            throw new AccountConflictException(
                    "Account is already active");
        }

        if (!account.isRoleAssociationValid()) {
            throw new AccountConflictException(
                    "Account role association is invalid");
        }

        account.setActive(true);

        // Preserve tokenVersion and passwordChangeRequired.
        // Previously revoked tokens must remain invalid.

        UserAccount savedAccount =
                userAccountRepository.saveAndFlush(account);

        return buildResponse(
                HttpStatus.OK,
                "Account activated successfully",
                convertToResponse(savedAccount));
    }


    // =====================================================
    // 5. Deactivate Account
    // =====================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<AccountResponse> deactivateAccount(
            Long id,
            AccountPrincipal principal) {

        securityLockRepository.lockAccountManagement();

        validateAdministrator(principal);

        if (principal.getAccountId().equals(id)) {
            throw new AccountConflictException(
                    "Administrators cannot deactivate their own account");
        }

        UserAccount account = lockAccountById(id);

        if (!account.isActive()) {
            throw new AccountConflictException(
                    "Account is already inactive");
        }

        validateAdministratorDeactivation(account);

        account.setActive(false);

        incrementTokenVersion(account);

        UserAccount savedAccount =
                userAccountRepository.saveAndFlush(account);

        return buildResponse(
                HttpStatus.OK,
                "Account deactivated successfully",
                convertToResponse(savedAccount));
    }

    // =====================================================
    // 6. Reset Account Password
    // =====================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<AccountResponse> resetPassword(
            Long id,
            AccountPasswordResetRequest request,
            AccountPrincipal principal) {

        securityLockRepository.lockAccountManagement();

        validateAdministrator(principal);

        if (request == null) {

            throw new InvalidAccountRequestException(
                    "Password reset request is required");
        }

        validateAccountId(id);

        if (principal.getAccountId().equals(id)) {

            throw new AccountConflictException(
                    "Use change password to update your own password");
        }

        UserAccount account = lockAccountById(id);

        if (!account.isRoleAssociationValid()) {

            throw new AccountConflictException(
                    "Account role association is invalid");
        }

        passwordPolicy.validateNewPassword(
                request.getNewPassword(),
                request.getConfirmPassword());

        passwordPolicy.validatePasswordReuse(
                request.getNewPassword(),
                account.getPasswordHash());

        account.setPasswordHash(
                passwordPolicy.encodePassword(
                        request.getNewPassword()));

        account.setPasswordChangeRequired(true);

        incrementTokenVersion(account);

        UserAccount savedAccount =
                userAccountRepository.saveAndFlush(account);

        return buildResponse(
                HttpStatus.OK,
                "Account password reset successfully",
                convertToResponse(savedAccount));
    }
    
    // =====================================================
    // 7. Change Own Password
    // =====================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<String> changePassword(
            ChangePasswordRequest request,
            AccountPrincipal principal) {

        UserAccount account =
                lockAuthenticatedAccount(principal);

        if (request == null) {

            throw new InvalidAccountRequestException(
                    "Change password request is required");
        }

        passwordPolicy.validateByteLength(
                request.getCurrentPassword());

        if (!passwordPolicy.matches(
                request.getCurrentPassword(),
                account.getPasswordHash())) {

            throw new InvalidAccountRequestException(
                    "Current password is incorrect");
        }

        passwordPolicy.validateNewPassword(
                request.getNewPassword(),
                request.getConfirmPassword());

        passwordPolicy.validatePasswordReuse(
                request.getNewPassword(),
                account.getPasswordHash());

        account.setPasswordHash(
                passwordPolicy.encodePassword(
                        request.getNewPassword()));

        account.setPasswordChangeRequired(false);

        incrementTokenVersion(account);

        userAccountRepository.saveAndFlush(account);

        return buildResponse(
                HttpStatus.OK,
                "Password changed successfully",
                "Please log in again using your new password");
    }
    
    // =====================================================
    // 8. Get Authenticated User
    // =====================================================

    @Transactional(
            readOnly = true,
            isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<AuthenticatedUserResponse>
            getAuthenticatedUser(AccountPrincipal principal) {

        validateAuthenticatedPrincipal(principal);

        UserAccount account =
                userAccountRepository
                        .findById(principal.getAccountId())
                        .orElseThrow(() ->
                                new BadCredentialsException(
                                        "Authentication failed"));

        validateAuthenticatedAccountState(
                account,
                principal);

        validateAuthenticatedProfile(account);

        return buildResponse(
                HttpStatus.OK,
                "Authenticated user retrieved successfully",
                convertToAuthenticatedUserResponse(account));
    }


    // =====================================================
    // 9. Logout and Revoke Authentication Tokens
    // =====================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<String> logout(
            AccountPrincipal principal) {

        UserAccount account =
                lockAuthenticatedAccount(principal);

        incrementTokenVersion(account);

        userAccountRepository.saveAndFlush(account);

        return buildResponse(
                HttpStatus.OK,
                "Logout successful",
                "Existing authentication tokens have been revoked");
    }
    
    
    // =====================================================
    // PRIVATE REUSABLE HELPER METHODS
    // =====================================================


    // Helper 1 - Find Account By ID

    private UserAccount findAccountById(Long id) {

        validateAccountId(id);

        return userAccountRepository.findById(id)
                .orElseThrow(() ->
                        new AccountNotFoundException(
                                "Account not found with ID: " + id));
    }


    // Helper 2 - Lock Account By ID

    private UserAccount lockAccountById(Long id) {

        validateAccountId(id);

        return userAccountRepository.findByIdForUpdate(id)
                .orElseThrow(() ->
                        new AccountNotFoundException(
                                "Account not found with ID: " + id));
    }


    // Helper 3 - Validate Account ID

    private void validateAccountId(Long id) {

        if (id == null || id <= 0) {
            throw new InvalidAccountRequestException(
                    "Account ID must be positive");
        }
    }


    // Helper 4 - Normalize Login Email

    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new InvalidAccountRequestException(
                    "Email is required");
        }

        String normalizedEmail =
                email.trim().toLowerCase(Locale.ROOT);

        if (normalizedEmail.length() > 150
                || !normalizedEmail.matches(
                        "^[^\\s@]+@[^\\s@]+$")) {

            throw new InvalidAccountRequestException(
                    "Enter a valid email address");
        }

        return normalizedEmail;
    }


    // Helper 5 - Validate Duplicate Email

    private void validateDuplicateEmail(String email) {

        if (userAccountRepository.existsByEmailIgnoreCase(email)) {

            throw new AccountConflictException(
                    "An account with this email already exists");
        }
    }


    // Helper 6 - Validate Role Association

    private void validateRoleAssociation(
            UserRole role,
            Long customerId,
            Long deliveryAgentId) {

        if (role == null) {
            throw new InvalidAccountRequestException(
                    "Account role is required");
        }

        if ((customerId != null && customerId <= 0)
                || (deliveryAgentId != null
                    && deliveryAgentId <= 0)) {

            throw new InvalidAccountRequestException(
                    "Profile ID must be positive");
        }

        switch (role) {

            case ADMIN, OPERATIONS_MANAGER -> {

                if (customerId != null
                        || deliveryAgentId != null) {

                    throw new InvalidAccountRequestException(
                            "Staff accounts cannot have linked profiles");
                }
            }

            case CUSTOMER -> {

                if (customerId == null
                        || deliveryAgentId != null) {

                    throw new InvalidAccountRequestException(
                            "Customer account requires only a customer profile");
                }
            }

            case DELIVERY_AGENT -> {

                if (deliveryAgentId == null
                        || customerId != null) {

                    throw new InvalidAccountRequestException(
                            "Delivery agent account requires only an agent profile");
                }
            }
        }
    }


    // Helper 7 - Associate Account With Profile

    private void associateProfile(
            UserAccount account,
            AccountCreateRequest request) {

        switch (account.getRole()) {

            case ADMIN, OPERATIONS_MANAGER -> {
                // Staff accounts have no linked profiles.
            }

            case CUSTOMER -> {

                Customer customer =
                        lockActiveCustomer(
                                request.getCustomerId());

                if (userAccountRepository
                        .existsByCustomer_Id(customer.getId())) {

                    throw new AccountConflictException(
                            "Customer already has an associated account");
                }

                account.setCustomer(customer);
            }

            case DELIVERY_AGENT -> {

                DeliveryAgent agent =
                        lockActiveDeliveryAgent(
                                request.getDeliveryAgentId());

                if (userAccountRepository
                        .existsByDeliveryAgent_Id(agent.getId())) {

                    throw new AccountConflictException(
                            "Delivery agent already has an associated account");
                }

                account.setDeliveryAgent(agent);
            }
        }
    }


    // Helper 8 - Lock and Validate Customer

    private Customer lockActiveCustomer(Long customerId) {

        Customer customer =
                customerRepository.findByIdForUpdate(customerId)
                        .orElseThrow(() ->
                                new AccountNotFoundException(
                                        "Customer profile not found"));

        if (!customer.isActive()) {

            throw new AccountConflictException(
                    "Customer profile is inactive");
        }

        return customer;
    }


    // Helper 9 - Lock and Validate Delivery Agent

    private DeliveryAgent lockActiveDeliveryAgent(Long agentId) {

        DeliveryAgent agent =
                deliveryAgentRepository.findByIdForUpdate(agentId)
                        .orElseThrow(() ->
                                new AccountNotFoundException(
                                        "Delivery agent profile not found"));

        if (!agent.isActive()) {

            throw new AccountConflictException(
                    "Delivery agent profile is inactive");
        }

        return agent;
    }


    // Helper 10 - Validate and Lock Linked Profile

    private void validateAndLockLinkedProfile(
            UserAccount account) {

        if (!account.isRoleAssociationValid()) {

            throw new AccountConflictException(
                    "Account role association is invalid");
        }

        switch (account.getRole()) {

            case ADMIN, OPERATIONS_MANAGER -> {
                // No linked profile.
            }

            case CUSTOMER ->
                    lockActiveCustomer(
                            account.getCustomer().getId());

            case DELIVERY_AGENT ->
                    lockActiveDeliveryAgent(
                            account.getDeliveryAgent().getId());
        }
    }


    // Helper 11 - Validate Administrator for Write Operations

    private void validateAdministrator(
            AccountPrincipal principal) {

        validatePrincipal(principal);

        UserAccount administrator =
                userAccountRepository
                        .findByIdForUpdate(
                                principal.getAccountId())
                        .orElseThrow(() ->
                                new BadCredentialsException(
                                        "Authentication failed"));

        validateAdministratorState(
                administrator,
                principal);
    }


    // Helper 12 - Validate Administrator for Read Operations

    private void validateAdministratorForRead(
            AccountPrincipal principal) {

        validatePrincipal(principal);

        UserAccount administrator =
                userAccountRepository
                        .findById(principal.getAccountId())
                        .orElseThrow(() ->
                                new BadCredentialsException(
                                        "Authentication failed"));

        validateAdministratorState(
                administrator,
                principal);
    }


    // Helper 13 - Validate Principal

    private void validatePrincipal(
            AccountPrincipal principal) {

        if (principal == null
                || principal.getAccountId() == null
                || !principal.isEnabled()) {

            throw new BadCredentialsException(
                    "Authentication failed");
        }

        if (principal.getRole() != UserRole.ADMIN) {

            throw new AccessDeniedException(
                    "Access denied");
        }
    }


    // Helper 14 - Validate Current Administrator State

    private void validateAdministratorState(
            UserAccount administrator,
            AccountPrincipal principal) {

        if (!administrator.isActive()
                || !administrator.isRoleAssociationValid()
                || administrator.getTokenVersion()
                        != principal.getTokenVersion()) {

            throw new BadCredentialsException(
                    "Authentication failed");
        }

        if (administrator.getRole() != UserRole.ADMIN
                || administrator.isPasswordChangeRequired()) {

            throw new AccessDeniedException(
                    "Access denied");
        }
    }


    // Helper 15 - Protect Last Active Administrator

    private void validateAdministratorDeactivation(
            UserAccount account) {

        if (account.getRole() == UserRole.ADMIN) {

            long activeAdministrators =
                    userAccountRepository
                            .countByRoleAndActiveTrue(
                                    UserRole.ADMIN);

            if (activeAdministrators <= 1) {

                throw new AccountConflictException(
                        "The last active administrator cannot be deactivated");
            }
        }
    }


    // Helper 16 - Increment Token Version

    private void incrementTokenVersion(
            UserAccount account) {

        if (account.getTokenVersion() == Long.MAX_VALUE) {

            throw new AccountConflictException(
                    "Account token version limit reached");
        }

        account.setTokenVersion(
                account.getTokenVersion() + 1);
    }


    // Helper 17 - Validate Pagination

    private void validatePagination(
            int pageNumber,
            int pageSize) {

        if (pageNumber < 0) {

            throw new InvalidAccountRequestException(
                    "Page number cannot be negative");
        }

        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {

            throw new InvalidAccountRequestException(
                    "Page size must be between 1 and 100");
        }
    }


    // Helper 18 - Resolve Sorting

    private Sort resolveSort(
            String sortBy,
            String direction) {

        if (sortBy == null
                || !ALLOWED_SORT_FIELDS.contains(sortBy)) {

            throw new InvalidAccountRequestException(
                    "Invalid account sorting field");
        }

        if (direction == null) {

            throw new InvalidAccountRequestException(
                    "Sort direction is required");
        }

        Sort.Direction sortDirection =
                switch (direction.trim()
                        .toLowerCase(Locale.ROOT)) {

                    case "asc" -> Sort.Direction.ASC;

                    case "desc" -> Sort.Direction.DESC;

                    default ->
                            throw new InvalidAccountRequestException(
                                    "Sort direction must be asc or desc");
                };

        Sort sort = Sort.by(sortDirection, sortBy);

        // Stable pagination when primary sort values are equal.

        if (!"id".equals(sortBy)) {
            sort = sort.and(Sort.by("id").ascending());
        }

        return sort;
    }


    // Helper 19 - Convert Entity to Response DTO

    private AccountResponse convertToResponse(
            UserAccount account) {

        AccountResponse response = new AccountResponse();

        response.setId(account.getId());
        response.setEmail(account.getEmail());
        response.setRole(account.getRole());
        response.setActive(account.isActive());

        response.setPasswordChangeRequired(
                account.isPasswordChangeRequired());

        response.setCustomerId(
                account.getCustomer() == null
                        ? null
                        : account.getCustomer().getId());

        response.setDeliveryAgentId(
                account.getDeliveryAgent() == null
                        ? null
                        : account.getDeliveryAgent().getId());

        response.setCreatedAt(account.getCreatedAt());
        response.setUpdatedAt(account.getUpdatedAt());

        return response;
    }


    // Helper 20 - Generic Response Builder

    private <T> ResponseStructure<T> buildResponse(
            HttpStatus status,
            String message,
            T data) {

        ResponseStructure<T> response =
                new ResponseStructure<>();

        response.setStatusCode(status.value());
        response.setMessage(message);
        response.setData(data);

        return response;
    }
    
    

    // Helper 21 - Validate Authenticated Principal

    private void validateAuthenticatedPrincipal(
            AccountPrincipal principal) {

        if (principal == null
                || principal.getAccountId() == null
                || principal.getAccountId() <= 0
                || principal.getRole() == null
                || !principal.isEnabled()) {

            throw new BadCredentialsException(
                    "Authentication failed");
        }
    }


    // Helper 22 - Validate Current Authenticated Account State

    private void validateAuthenticatedAccountState(
            UserAccount account,
            AccountPrincipal principal) {

        if (!account.isActive()
                || !account.isRoleAssociationValid()
                || account.getRole() != principal.getRole()
                || account.getTokenVersion()
                        != principal.getTokenVersion()) {

            throw new BadCredentialsException(
                    "Authentication failed");
        }

        // Password change required is intentionally permitted
        // for change password, authenticated user and logout.
    }


    // Helper 23 - Validate Authenticated Profile

    private void validateAuthenticatedProfile(
            UserAccount account) {

        switch (account.getRole()) {

            case ADMIN, OPERATIONS_MANAGER -> {
                // Staff accounts have no linked profile.
            }

            case CUSTOMER -> {

                if (!account.getCustomer().isActive()) {

                    throw new BadCredentialsException(
                            "Authentication failed");
                }
            }

            case DELIVERY_AGENT -> {

                if (!account.getDeliveryAgent().isActive()) {

                    throw new BadCredentialsException(
                            "Authentication failed");
                }
            }
        }
    }


    // Helper 24 - Lock Authenticated Profile

    private void lockAuthenticatedProfile(
            UserAccount account) {

        switch (account.getRole()) {

            case ADMIN, OPERATIONS_MANAGER -> {
                // Staff accounts have no linked profile.
            }

            case CUSTOMER -> {

                Customer customer =
                        customerRepository.findByIdForUpdate(
                                account.getCustomer().getId())
                                .orElseThrow(() ->
                                        new BadCredentialsException(
                                                "Authentication failed"));

                if (!customer.isActive()) {

                    throw new BadCredentialsException(
                            "Authentication failed");
                }
            }

            case DELIVERY_AGENT -> {

                DeliveryAgent agent =
                        deliveryAgentRepository.findByIdForUpdate(
                                account.getDeliveryAgent().getId())
                                .orElseThrow(() ->
                                        new BadCredentialsException(
                                                "Authentication failed"));

                if (!agent.isActive()) {

                    throw new BadCredentialsException(
                            "Authentication failed");
                }
            }
        }
    }


    // Helper 25 - Lock Authenticated Account

    private UserAccount lockAuthenticatedAccount(
            AccountPrincipal principal) {

        validateAuthenticatedPrincipal(principal);

        // Use a shared account-management lock to serialize
        // account security mutations consistently.

        securityLockRepository.lockAccountManagement();

        UserAccount account =
                userAccountRepository
                        .findByIdForUpdate(
                                principal.getAccountId())
                        .orElseThrow(() ->
                                new BadCredentialsException(
                                        "Authentication failed"));

        validateAuthenticatedAccountState(
                account,
                principal);

        lockAuthenticatedProfile(account);

        return account;
    }


    // Helper 26 - Convert Authenticated User Response

    private AuthenticatedUserResponse
            convertToAuthenticatedUserResponse(
                    UserAccount account) {

        AuthenticatedUserResponse response =
                new AuthenticatedUserResponse();

        response.setId(account.getId());
        response.setEmail(account.getEmail());
        response.setRole(account.getRole());
        response.setActive(account.isActive());

        response.setPasswordChangeRequired(
                account.isPasswordChangeRequired());

        response.setCustomerId(
                account.getCustomer() == null
                        ? null
                        : account.getCustomer().getId());

        response.setDeliveryAgentId(
                account.getDeliveryAgent() == null
                        ? null
                        : account.getDeliveryAgent().getId());

        return response;
    }

}
