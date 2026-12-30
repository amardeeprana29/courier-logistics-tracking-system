package com.courier.logistics.security;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import com.courier.logistics.enums.UserRole;

class AccountPrincipalTest {

    private AccountPrincipal createPrincipal(
            UserRole role,
            boolean active) {

        return new AccountPrincipal(
                1L,
                "account@example.com",
                "{bcrypt}test-hash",
                role,
                active,
                true,
                0L,
                null,
                null);
    }


    // 1. Verify All Role Authorities

    @Test
    void shouldGenerateCorrectRoleAuthorities() {

        for (UserRole role : UserRole.values()) {

            AccountPrincipal principal =
                    createPrincipal(role, true);

            assertEquals(
                    1,
                    principal.getAuthorities().size());

            assertEquals(
                    "ROLE_" + role.name(),
                    principal.getAuthorities()
                            .iterator()
                            .next()
                            .getAuthority());
        }
    }


    // 2. Verify Active Account

    @Test
    void shouldEnableActiveAccount() {

        assertTrue(
                createPrincipal(
                        UserRole.ADMIN,
                        true).isEnabled());
    }


    // 3. Verify Inactive Account

    @Test
    void shouldDisableInactiveAccount() {

        assertFalse(
                createPrincipal(
                        UserRole.ADMIN,
                        false).isEnabled());
    }


    // 4. Verify Credential Erasure

    @Test
    void shouldErasePasswordHash() {

        AccountPrincipal principal =
                createPrincipal(UserRole.ADMIN, true);

        assertNotNull(principal.getPassword());

        principal.eraseCredentials();

        assertNull(principal.getPassword());
    }


    // 5. Verify Mandatory Password Change Flag

    @Test
    void shouldPreservePasswordChangeRequirement() {

        AccountPrincipal principal =
                createPrincipal(UserRole.ADMIN, true);

        assertTrue(
                principal.isPasswordChangeRequired());

        assertTrue(
                principal.isCredentialsNonExpired());
    }


    // 6. Verify Account Information

    @Test
    void shouldPreserveAccountInformation() {

        AccountPrincipal principal =
                new AccountPrincipal(
                        10L,
                        "customer@example.com",
                        "{bcrypt}test-hash",
                        UserRole.CUSTOMER,
                        true,
                        false,
                        3L,
                        5L,
                        null);

        assertEquals(10L, principal.getAccountId());

        assertEquals(
                "customer@example.com",
                principal.getUsername());

        assertEquals(
                UserRole.CUSTOMER,
                principal.getRole());

        assertEquals(3L, principal.getTokenVersion());

        assertEquals(5L, principal.getCustomerId());

        assertNull(principal.getDeliveryAgentId());

        assertFalse(
                principal.isPasswordChangeRequired());
    }
}