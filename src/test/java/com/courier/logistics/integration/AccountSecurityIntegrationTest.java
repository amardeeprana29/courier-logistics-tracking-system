
package com.courier.logistics.integration;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import java.util.concurrent.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.courier.logistics.dto.*;
import com.courier.logistics.entity.UserAccount;
import com.courier.logistics.enums.UserRole;
import com.courier.logistics.exception.AccountConflictException;
import com.courier.logistics.repository.UserAccountRepository;
import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.service.*;

class AccountSecurityIntegrationTest
        extends IntegrationTestSupport {

    @Autowired
    private AccountManagementService accountService;

    @Autowired
    private AccountAuthenticationService authenticationService;

    @Autowired
    private AdminBootstrapService bootstrapService;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final String PASSWORD =
            "Initial Test Password";

    private static final String NEW_PASSWORD =
            "Updated Test Password";

    private static final String RESET_PASSWORD =
            "Temporary Reset Password";

    private String prefix;


    // ==================== Setup and Cleanup ====================

    @BeforeEach
    void prepareSecurityFixtures() {

        assertEquals(
                0L,
                userAccountRepository.count(),
                "Security integration tests require an empty account table");

        prefix = "security-it-" + UUID.randomUUID() + "-";
    }


    @AfterEach
    void cleanSecurityFixtures() {

        if (prefix != null) {

            jdbcTemplate.update(
                    "DELETE FROM user_accounts WHERE email LIKE ?",
                    prefix + "%");
        }
    }


    // ==================== Reusable Helpers ====================

    private String email(String name) {

        return prefix + name + "@example.com";
    }


    private AccountPrincipal login(
            String email,
            String password) {

        LoginRequest request = new LoginRequest();

        request.setEmail(email);
        request.setPassword(password);

        return authenticationService.authenticate(request);
    }


    private void changePassword(
            AccountPrincipal principal,
            String currentPassword,
            String newPassword) {

        ChangePasswordRequest request =
                new ChangePasswordRequest();

        request.setCurrentPassword(currentPassword);
        request.setNewPassword(newPassword);
        request.setConfirmPassword(newPassword);

        accountService.changePassword(request, principal);
    }


    private AccountPrincipal createReadyAdministrator() {

        String adminEmail = email("admin");

        assertTrue(bootstrapService.bootstrapAdministrator(
                adminEmail, PASSWORD));

        AccountPrincipal initialPrincipal =
                login(adminEmail, PASSWORD);

        assertTrue(initialPrincipal.isPasswordChangeRequired());

        changePassword(
                initialPrincipal,
                PASSWORD,
                NEW_PASSWORD);

        return login(adminEmail, NEW_PASSWORD);
    }


    private AccountResponse createAccount(
            AccountPrincipal admin,
            String name,
            UserRole role,
            Long linkedCustomerId,
            Long linkedAgentId) {

        AccountCreateRequest request =
                new AccountCreateRequest();

        request.setEmail(email(name));
        request.setPassword(PASSWORD);
        request.setConfirmPassword(PASSWORD);
        request.setRole(role);
        request.setCustomerId(linkedCustomerId);
        request.setDeliveryAgentId(linkedAgentId);

        var response =
                accountService.createAccount(request, admin);

        assertEquals(201, response.getStatusCode());

        return response.getData();
    }


    private UserAccount storedAccount(Long id) {

        return userAccountRepository.findById(id)
                .orElseThrow();
    }


    private boolean[] runConcurrently(
            Callable<Boolean> first,
            Callable<Boolean> second) throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {

            Future<Boolean> firstResult =
                    executor.submit(() -> {

                        ready.countDown();

                        if (!start.await(10, TimeUnit.SECONDS)) {
                            throw new IllegalStateException(
                                    "Concurrent test start timeout");
                        }

                        return first.call();
                    });

            Future<Boolean> secondResult =
                    executor.submit(() -> {

                        ready.countDown();

                        if (!start.await(10, TimeUnit.SECONDS)) {
                            throw new IllegalStateException(
                                    "Concurrent test start timeout");
                        }

                        return second.call();
                    });

            assertTrue(ready.await(10, TimeUnit.SECONDS));

            start.countDown();

            return new boolean[] {
                    firstResult.get(30, TimeUnit.SECONDS),
                    secondResult.get(30, TimeUnit.SECONDS)
            };

        } finally {

            start.countDown();

            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(
                            30, TimeUnit.SECONDS));
        }
    }


    // ==================== Test 1 ====================

    @Test
    void shouldBootstrapOnlyOneAdministratorConcurrently()
            throws Exception {

        boolean[] results = runConcurrently(

                () -> bootstrapService.bootstrapAdministrator(
                        email("bootstrap-a"), PASSWORD),

                () -> bootstrapService.bootstrapAdministrator(
                        email("bootstrap-b"), PASSWORD)
        );

        assertNotEquals(results[0], results[1]);

        assertEquals(
                1L,
                userAccountRepository.countByRoleAndActiveTrue(
                        UserRole.ADMIN));

        assertEquals(1L, userAccountRepository.count());
    }


    // ==================== Test 2 ====================

    @Test
    void shouldEnforceInitialPasswordChange() {

        String adminEmail = email("initial-admin");

        assertTrue(bootstrapService.bootstrapAdministrator(
                adminEmail, PASSWORD));

        AccountPrincipal principal =
                login(adminEmail, PASSWORD);

        assertTrue(principal.isPasswordChangeRequired());

        assertNull(principal.getPassword());

        assertThrows(
                AccessDeniedException.class,
                () -> accountService.getAllAccounts(
                        0, 10, "id", "asc", principal));

        changePassword(principal, PASSWORD, NEW_PASSWORD);

        assertThrows(
                BadCredentialsException.class,
                () -> login(adminEmail, PASSWORD));

        AccountPrincipal updated =
                login(adminEmail, NEW_PASSWORD);

        assertFalse(updated.isPasswordChangeRequired());

        assertEquals(1L, updated.getTokenVersion());
    }


    // ==================== Test 3 ====================

    @Test
    void shouldProvisionCustomerAndRevokeCredentialsOnLogout() {

        AccountPrincipal admin = createReadyAdministrator();

        AccountResponse customer = createAccount(
                admin,
                "customer",
                UserRole.CUSTOMER,
                customerId,
                null);

        UserAccount persisted = storedAccount(customer.getId());

        assertTrue(persisted.getPasswordHash()
                .startsWith("{bcrypt}"));

        assertTrue(passwordEncoder.matches(
                PASSWORD, persisted.getPasswordHash()));

        AccountPrincipal principal =
                login(customer.getEmail(), PASSWORD);

        assertEquals(customerId, principal.getCustomerId());

        changePassword(principal, PASSWORD, NEW_PASSWORD);

        AccountPrincipal updated =
                login(customer.getEmail(), NEW_PASSWORD);

        assertFalse(updated.isPasswordChangeRequired());

        accountService.logout(updated);

        assertEquals(
                2L,
                storedAccount(customer.getId()).getTokenVersion());

        assertThrows(
                BadCredentialsException.class,
                () -> accountService.getAuthenticatedUser(updated));

        assertDoesNotThrow(
                () -> login(customer.getEmail(), NEW_PASSWORD));
    }


    // ==================== Test 4 ====================

    @Test
    void shouldRejectInactiveDeliveryAgentProfile() {

        AccountPrincipal admin = createReadyAdministrator();

        AccountResponse agent = createAccount(
                admin,
                "agent",
                UserRole.DELIVERY_AGENT,
                null,
                agentId);

        AccountPrincipal principal =
                login(agent.getEmail(), PASSWORD);

        jdbcTemplate.update(
                "UPDATE delivery_agents SET active = false WHERE id = ?",
                agentId);

        assertThrows(
                BadCredentialsException.class,
                () -> login(agent.getEmail(), PASSWORD));

        assertThrows(
                BadCredentialsException.class,
                () -> accountService.getAuthenticatedUser(principal));
    }


    // ==================== Test 5 ====================

    @Test
    void shouldRejectDuplicateEmailAndProfileAssociation() {

        AccountPrincipal admin = createReadyAdministrator();

        createAccount(
                admin,
                "customer",
                UserRole.CUSTOMER,
                customerId,
                null);

        assertThrows(
                AccountConflictException.class,
                () -> createAccount(
                        admin,
                        "customer",
                        UserRole.OPERATIONS_MANAGER,
                        null,
                        null));

        assertThrows(
                AccountConflictException.class,
                () -> createAccount(
                        admin,
                        "another-customer",
                        UserRole.CUSTOMER,
                        customerId,
                        null));
    }


    // ==================== Test 6 ====================

    @Test
    void shouldProtectAdministratorsFromConcurrentDeactivation()
            throws Exception {

        AccountPrincipal firstAdmin =
                createReadyAdministrator();

        AccountResponse secondAccount = createAccount(
                firstAdmin,
                "second-admin",
                UserRole.ADMIN,
                null,
                null);

        AccountPrincipal initialSecond =
                login(secondAccount.getEmail(), PASSWORD);

        changePassword(
                initialSecond,
                PASSWORD,
                NEW_PASSWORD);

        AccountPrincipal secondAdmin =
                login(secondAccount.getEmail(), NEW_PASSWORD);

        boolean[] results = runConcurrently(

                () -> deactivate(firstAdmin, secondAdmin),

                () -> deactivate(secondAdmin, firstAdmin)
        );

        assertNotEquals(results[0], results[1]);

        assertEquals(
                1L,
                userAccountRepository.countByRoleAndActiveTrue(
                        UserRole.ADMIN));
    }


    private boolean deactivate(
            AccountPrincipal actor,
            AccountPrincipal target) {

        try {

            accountService.deactivateAccount(
                    target.getAccountId(), actor);

            return true;

        } catch (BadCredentialsException ex) {

            return false;
        }
    }


    // ==================== Test 7 ====================

    @Test
    void shouldResetDeactivateAndReactivateAccount() {

        AccountPrincipal admin = createReadyAdministrator();

        AccountResponse account = createAccount(
                admin,
                "manager",
                UserRole.OPERATIONS_MANAGER,
                null,
                null);

        AccountPrincipal original =
                login(account.getEmail(), PASSWORD);

        accountService.deactivateAccount(
                account.getId(), admin);

        assertFalse(storedAccount(account.getId()).isActive());

        assertThrows(
                BadCredentialsException.class,
                () -> login(account.getEmail(), PASSWORD));

        AccountPasswordResetRequest request =
                new AccountPasswordResetRequest();

        request.setNewPassword(RESET_PASSWORD);
        request.setConfirmPassword(RESET_PASSWORD);

        accountService.resetPassword(
                account.getId(), request, admin);

        assertFalse(storedAccount(account.getId()).isActive());

        accountService.activateAccount(account.getId(), admin);

        UserAccount reactivated = storedAccount(account.getId());

        assertTrue(reactivated.isActive());
        assertTrue(reactivated.isPasswordChangeRequired());

        assertEquals(2L, reactivated.getTokenVersion());

        assertThrows(
                BadCredentialsException.class,
                () -> accountService.getAuthenticatedUser(original));

        assertThrows(
                BadCredentialsException.class,
                () -> login(account.getEmail(), PASSWORD));

        assertDoesNotThrow(
                () -> login(account.getEmail(), RESET_PASSWORD));
    }


    // ==================== Test 8 ====================

    @Test
    void shouldRetrieveAndPaginateAccounts() {

        AccountPrincipal admin = createReadyAdministrator();

        AccountResponse manager = createAccount(
                admin,
                "manager",
                UserRole.OPERATIONS_MANAGER,
                null,
                null);

        createAccount(
                admin,
                "customer",
                UserRole.CUSTOMER,
                customerId,
                null);

        var result = accountService.getAccountById(
                manager.getId(), admin);

        assertEquals(manager.getEmail(),
                result.getData().getEmail());

        var page = accountService.getAllAccounts(
                0, 1, "id", "asc", admin).getData();

        assertEquals(3L, page.getTotalElements());
        assertEquals(3, page.getTotalPages());
        assertEquals(1, page.getContent().size());
    }


    // ==================== Test 9 ====================

    @Test
    void shouldRejectInvalidRoleAssociationAtDatabaseLevel() {

        DataAccessException exception = assertThrows(
                DataAccessException.class,
                () -> jdbcTemplate.update(
                        """
                        INSERT INTO user_accounts (
                            email,
                            password_hash,
                            role,
                            active,
                            password_change_required,
                            token_version,
                            version,
                            created_at,
                            updated_at
                        )
                        VALUES (
                            ?, ?, 'CUSTOMER',
                            true, true, 0, 0, NOW(6), NOW(6)
                        )
                        """,
                        email("invalid"),
                        "{bcrypt}test-only"));

        assertTrue(
                exception.getMostSpecificCause()
                        .getMessage()
                        .contains("chk_user_account_role_association"));
    }
}
