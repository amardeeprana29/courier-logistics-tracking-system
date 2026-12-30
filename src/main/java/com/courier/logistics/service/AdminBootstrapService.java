package com.courier.logistics.service;

import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.courier.logistics.entity.UserAccount;
import com.courier.logistics.enums.UserRole;
import com.courier.logistics.repository.SecurityLockRepository;
import com.courier.logistics.repository.UserAccountRepository;
import com.courier.logistics.security.PasswordPolicy;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminBootstrapService {

    private final UserAccountRepository userAccountRepository;
    private final SecurityLockRepository securityLockRepository;
    private final PasswordPolicy passwordPolicy;


    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean bootstrapAdministrator(
            String email,
            String password) {

        securityLockRepository.lockAccountManagement();

        // Never create another administrator if one is active.

        if (userAccountRepository
                .countByRoleAndActiveTrue(UserRole.ADMIN) > 0) {

            return false;
        }

        // Bootstrap is only intended for initial setup.

        if (userAccountRepository.count() > 0) {

            throw new IllegalStateException(
                    "Administrator bootstrap requires an empty account table");
        }

        if (email == null || email.isBlank()) {

            throw new IllegalStateException(
                    "Administrator bootstrap email is required");
        }

        String normalizedEmail =
                email.trim().toLowerCase(Locale.ROOT);

        if (normalizedEmail.length() > 150
                || !normalizedEmail.matches(
                        "^[^\\s@]+@[^\\s@]+$")) {

            throw new IllegalStateException(
                    "Administrator bootstrap email is invalid");
        }

        passwordPolicy.validateNewPassword(password);

        UserAccount administrator = new UserAccount();

        administrator.setEmail(normalizedEmail);
        administrator.setPasswordHash(
                passwordPolicy.encodePassword(password));

        administrator.setRole(UserRole.ADMIN);
        administrator.setActive(true);
        administrator.setPasswordChangeRequired(true);
        administrator.setTokenVersion(0L);

        userAccountRepository.saveAndFlush(administrator);

        return true;
    }
}