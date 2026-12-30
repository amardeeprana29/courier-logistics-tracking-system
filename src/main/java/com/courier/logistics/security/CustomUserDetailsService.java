package com.courier.logistics.security;

import java.util.Locale;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.courier.logistics.entity.UserAccount;
import com.courier.logistics.repository.UserAccountRepository;

@Service
public class CustomUserDetailsService
        implements UserDetailsService {


    // 1. Repository

    private final UserAccountRepository
            userAccountRepository;


    // 2. Constructor Injection

    public CustomUserDetailsService(
            UserAccountRepository userAccountRepository) {

        this.userAccountRepository =
                userAccountRepository;
    }


    // 3. Load Account for Authentication

    @Override
    @Transactional(readOnly = true)
    public AccountPrincipal loadUserByUsername(
            String email) {

        String normalizedEmail =
                normalizeEmail(email);

        UserAccount account =
                userAccountRepository
                    .findWithProfilesByEmailIgnoreCase(
                            normalizedEmail)
                    .orElseThrow(
                            this::authenticationFailure);

        validateAccount(account);

        return createPrincipal(account);
    }
    
 // Load Account for JWT Authentication

    @Transactional(readOnly = true)
    public AccountPrincipal loadUserByAccountId(Long accountId) {

        if (accountId == null || accountId <= 0) {

            throw authenticationFailure();
        }

        UserAccount account = userAccountRepository
                .findWithProfilesById(accountId)
                .orElseThrow(this::authenticationFailure);

        validateAccount(account);

        AccountPrincipal principal =
                createPrincipal(account);

        principal.eraseCredentials();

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


    // 5. Validate Account and Linked Profiles

    private void validateAccount(UserAccount account) {

        if (!account.isActive()) {

            throw authenticationFailure();
        }

        if (!account.isRoleAssociationValid()) {

            throw authenticationFailure();
        }

        switch (account.getRole()) {

            case CUSTOMER -> {

                if (!account.getCustomer().isActive()) {

                    throw authenticationFailure();
                }
            }

            case DELIVERY_AGENT -> {

                if (!account.getDeliveryAgent().isActive()) {

                    throw authenticationFailure();
                }
            }

            case ADMIN, OPERATIONS_MANAGER -> {

                // No linked business profile required.
            }
        }
    }


    // 6. Create Authenticated Principal

    private AccountPrincipal createPrincipal(
            UserAccount account) {

        Long customerId =
                account.getCustomer() == null
                    ? null
                    : account.getCustomer().getId();

        Long deliveryAgentId =
                account.getDeliveryAgent() == null
                    ? null
                    : account.getDeliveryAgent().getId();

        return new AccountPrincipal(
                account.getId(),
                account.getEmail(),
                account.getPasswordHash(),
                account.getRole(),
                account.isActive(),
                account.isPasswordChangeRequired(),
                account.getTokenVersion(),
                customerId,
                deliveryAgentId);
    }


    // 7. Generic Authentication Failure

    private UsernameNotFoundException
            authenticationFailure() {

        return new UsernameNotFoundException(
                "Authentication failed");
    }
}