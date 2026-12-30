package com.courier.logistics.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.core.userdetails
        .UsernameNotFoundException;

import com.courier.logistics.entity.Customer;
import com.courier.logistics.entity.DeliveryAgent;
import com.courier.logistics.entity.UserAccount;
import com.courier.logistics.enums.UserRole;
import com.courier.logistics.repository.UserAccountRepository;

class CustomUserDetailsServiceTest {

    private static final String EMAIL =
            "account@example.com";

    private UserAccountRepository repository;

    private CustomUserDetailsService service;


    @BeforeEach
    void setUp() {

        repository = mock(UserAccountRepository.class);

        service = new CustomUserDetailsService(repository);
    }


    // Reusable Account Fixture

    private UserAccount createAccount(UserRole role) {

        UserAccount account = new UserAccount();

        account.setId(1L);
        account.setEmail(EMAIL);
        account.setPasswordHash("{bcrypt}test-hash");
        account.setRole(role);
        account.setActive(true);
        account.setPasswordChangeRequired(true);
        account.setTokenVersion(2L);

        return account;
    }


    private void mockAccount(UserAccount account) {

        when(repository
                .findWithProfilesByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(account));
    }


    // 1. Load Active Administrator

    @Test
    void shouldLoadActiveAdministrator() {

        mockAccount(createAccount(UserRole.ADMIN));

        AccountPrincipal principal =
                service.loadUserByUsername(EMAIL);

        assertEquals(UserRole.ADMIN, principal.getRole());

        assertEquals(1L, principal.getAccountId());

        assertTrue(principal.isEnabled());

        assertNull(principal.getCustomerId());

        assertNull(principal.getDeliveryAgentId());
    }


    // 2. Load Operations Manager

    @Test
    void shouldLoadOperationsManager() {

        mockAccount(
                createAccount(UserRole.OPERATIONS_MANAGER));

        assertEquals(
                UserRole.OPERATIONS_MANAGER,
                service.loadUserByUsername(EMAIL)
                        .getRole());
    }


    // 3. Load Active Customer

    @Test
    void shouldLoadActiveCustomer() {

        Customer customer = mock(Customer.class);

        when(customer.getId()).thenReturn(5L);

        when(customer.isActive()).thenReturn(true);

        UserAccount account =
                createAccount(UserRole.CUSTOMER);

        account.setCustomer(customer);

        mockAccount(account);

        AccountPrincipal principal =
                service.loadUserByUsername(EMAIL);

        assertEquals(5L, principal.getCustomerId());

        assertEquals(UserRole.CUSTOMER, principal.getRole());

        assertNull(principal.getDeliveryAgentId());
    }


    // 4. Load Active Delivery Agent

    @Test
    void shouldLoadActiveDeliveryAgent() {

        DeliveryAgent agent = mock(DeliveryAgent.class);

        when(agent.getId()).thenReturn(7L);

        when(agent.isActive()).thenReturn(true);

        UserAccount account =
                createAccount(UserRole.DELIVERY_AGENT);

        account.setDeliveryAgent(agent);

        mockAccount(account);

        AccountPrincipal principal =
                service.loadUserByUsername(EMAIL);

        assertEquals(7L, principal.getDeliveryAgentId());

        assertNull(principal.getCustomerId());
    }


    // 5. Reject Missing Account

    @Test
    void shouldRejectMissingAccount() {

        when(repository
                .findWithProfilesByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.empty());

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.loadUserByUsername(EMAIL));
    }


    // 6. Reject Inactive Account

    @Test
    void shouldRejectInactiveAccount() {

        UserAccount account =
                createAccount(UserRole.ADMIN);

        account.setActive(false);

        mockAccount(account);

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.loadUserByUsername(EMAIL));
    }


    // 7. Reject Inactive Customer Profile

    @Test
    void shouldRejectInactiveCustomerProfile() {

        Customer customer = mock(Customer.class);

        when(customer.isActive()).thenReturn(false);

        UserAccount account =
                createAccount(UserRole.CUSTOMER);

        account.setCustomer(customer);

        mockAccount(account);

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.loadUserByUsername(EMAIL));
    }


    // 8. Reject Inactive Delivery Agent Profile

    @Test
    void shouldRejectInactiveDeliveryAgentProfile() {

        DeliveryAgent agent = mock(DeliveryAgent.class);

        when(agent.isActive()).thenReturn(false);

        UserAccount account =
                createAccount(UserRole.DELIVERY_AGENT);

        account.setDeliveryAgent(agent);

        mockAccount(account);

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.loadUserByUsername(EMAIL));
    }


    // 9. Reject Missing Customer Association

    @Test
    void shouldRejectMissingCustomerAssociation() {

        mockAccount(createAccount(UserRole.CUSTOMER));

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.loadUserByUsername(EMAIL));
    }


    // 10. Reject Missing Agent Association

    @Test
    void shouldRejectMissingAgentAssociation() {

        mockAccount(
                createAccount(UserRole.DELIVERY_AGENT));

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.loadUserByUsername(EMAIL));
    }


    // 11. Reject Invalid Administrator Association

    @Test
    void shouldRejectInvalidAdministratorAssociation() {

        UserAccount account =
                createAccount(UserRole.ADMIN);

        account.setCustomer(mock(Customer.class));

        mockAccount(account);

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.loadUserByUsername(EMAIL));
    }


    // 12. Normalize Login Email

    @Test
    void shouldNormalizeLoginEmail() {

        mockAccount(createAccount(UserRole.ADMIN));

        AccountPrincipal principal =
                service.loadUserByUsername(
                        "  ACCOUNT@EXAMPLE.COM  ");

        assertEquals(EMAIL, principal.getUsername());

        verify(repository)
                .findWithProfilesByEmailIgnoreCase(EMAIL);
    }


    // 13. Reject Blank Email

    @Test
    void shouldRejectBlankEmail() {

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.loadUserByUsername("   "));

        verifyNoInteractions(repository);
    }


    // 14. Preserve Mandatory Password Change

    @Test
    void shouldPreserveMandatoryPasswordChange() {

        mockAccount(createAccount(UserRole.ADMIN));

        assertTrue(
                service.loadUserByUsername(EMAIL)
                        .isPasswordChangeRequired());
    }


    // 15. Preserve Token Version

    @Test
    void shouldPreserveTokenVersion() {

        mockAccount(createAccount(UserRole.ADMIN));

        assertEquals(
                2L,
                service.loadUserByUsername(EMAIL)
                        .getTokenVersion());
    }
}