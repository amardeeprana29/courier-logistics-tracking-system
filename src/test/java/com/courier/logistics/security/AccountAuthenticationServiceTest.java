package com.courier.logistics.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.courier.logistics.config.AuthenticationConfig;
import com.courier.logistics.config.PasswordConfig;
import com.courier.logistics.dto.LoginRequest;
import com.courier.logistics.entity.Customer;
import com.courier.logistics.entity.DeliveryAgent;
import com.courier.logistics.entity.UserAccount;
import com.courier.logistics.enums.UserRole;
import com.courier.logistics.repository.UserAccountRepository;
import com.courier.logistics.service.AccountAuthenticationService;

class AccountAuthenticationServiceTest {

    private static final String EMAIL =
            "account@example.com";

    private static final String PASSWORD =
            "Courier Test Password";

    private UserAccountRepository repository;

    private PasswordEncoder passwordEncoder;

    private AccountAuthenticationService service;


    @BeforeEach
    void setUp() {

        repository = mock(UserAccountRepository.class);

        passwordEncoder =
                new PasswordConfig().passwordEncoder();

        PasswordPolicy passwordPolicy =
                new PasswordPolicy(passwordEncoder);

        CustomUserDetailsService userDetailsService =
                new CustomUserDetailsService(repository);

        AuthenticationConfig config =
                new AuthenticationConfig();

        AuthenticationManager authenticationManager =
                config.authenticationManager(
                        config.authenticationProvider(
                                userDetailsService,
                                passwordEncoder));

        service = new AccountAuthenticationService(
                authenticationManager,
                passwordPolicy);
    }


    // Reusable Account Fixture

    private UserAccount createAccount(UserRole role) {

        UserAccount account = new UserAccount();

        account.setId(1L);
        account.setEmail(EMAIL);
        account.setPasswordHash(
                passwordEncoder.encode(PASSWORD));

        account.setRole(role);
        account.setActive(true);
        account.setPasswordChangeRequired(true);
        account.setTokenVersion(2L);

        return account;
    }


    // Reusable Login Request

    private LoginRequest createRequest(
            String email,
            String password) {

        LoginRequest request = new LoginRequest();

        request.setEmail(email);
        request.setPassword(password);

        return request;
    }


    private void mockAccount(UserAccount account) {

        when(repository
                .findWithProfilesByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(account));
    }


    // 1. Authenticate Valid Administrator

    @Test
    void shouldAuthenticateValidAdministrator() {

        mockAccount(createAccount(UserRole.ADMIN));

        AccountPrincipal principal =
                service.authenticate(
                        createRequest(EMAIL, PASSWORD));

        assertEquals(1L, principal.getAccountId());

        assertEquals(
                UserRole.ADMIN,
                principal.getRole());

        assertEquals(EMAIL, principal.getUsername());
    }


    // 2. Authenticate Operations Manager

    @Test
    void shouldAuthenticateOperationsManager() {

        mockAccount(
                createAccount(UserRole.OPERATIONS_MANAGER));

        AccountPrincipal principal =
                service.authenticate(
                        createRequest(EMAIL, PASSWORD));

        assertEquals(
                UserRole.OPERATIONS_MANAGER,
                principal.getRole());
    }


    // 3. Authenticate Active Customer

    @Test
    void shouldAuthenticateActiveCustomer() {

        Customer customer = mock(Customer.class);

        when(customer.getId()).thenReturn(5L);

        when(customer.isActive()).thenReturn(true);

        UserAccount account =
                createAccount(UserRole.CUSTOMER);

        account.setCustomer(customer);

        mockAccount(account);

        AccountPrincipal principal =
                service.authenticate(
                        createRequest(EMAIL, PASSWORD));

        assertEquals(
                UserRole.CUSTOMER,
                principal.getRole());

        assertEquals(5L, principal.getCustomerId());
    }


    // 4. Authenticate Active Delivery Agent

    @Test
    void shouldAuthenticateActiveDeliveryAgent() {

        DeliveryAgent agent = mock(DeliveryAgent.class);

        when(agent.getId()).thenReturn(7L);

        when(agent.isActive()).thenReturn(true);

        UserAccount account =
                createAccount(UserRole.DELIVERY_AGENT);

        account.setDeliveryAgent(agent);

        mockAccount(account);

        AccountPrincipal principal =
                service.authenticate(
                        createRequest(EMAIL, PASSWORD));

        assertEquals(
                UserRole.DELIVERY_AGENT,
                principal.getRole());

        assertEquals(7L, principal.getDeliveryAgentId());
    }


    // 5. Reject Incorrect Password

    @Test
    void shouldRejectIncorrectPassword() {

        mockAccount(createAccount(UserRole.ADMIN));

        assertThrows(
                BadCredentialsException.class,
                () -> service.authenticate(
                        createRequest(
                                EMAIL,
                                "Incorrect Test Password")));
    }


    // 6. Reject Unknown Account

    @Test
    void shouldRejectUnknownAccount() {

        when(repository
                .findWithProfilesByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.empty());

        assertThrows(
                BadCredentialsException.class,
                () -> service.authenticate(
                        createRequest(EMAIL, PASSWORD)));
    }


    // 7. Reject Inactive Account

    @Test
    void shouldRejectInactiveAccount() {

        UserAccount account =
                createAccount(UserRole.ADMIN);

        account.setActive(false);

        mockAccount(account);

        assertThrows(
                BadCredentialsException.class,
                () -> service.authenticate(
                        createRequest(EMAIL, PASSWORD)));
    }


    // 8. Reject Inactive Customer Profile

    @Test
    void shouldRejectInactiveCustomerProfile() {

        Customer customer = mock(Customer.class);

        when(customer.isActive()).thenReturn(false);

        UserAccount account =
                createAccount(UserRole.CUSTOMER);

        account.setCustomer(customer);

        mockAccount(account);

        assertThrows(
                BadCredentialsException.class,
                () -> service.authenticate(
                        createRequest(EMAIL, PASSWORD)));
    }


    // 9. Reject Inactive Delivery Agent Profile

    @Test
    void shouldRejectInactiveAgentProfile() {

        DeliveryAgent agent = mock(DeliveryAgent.class);

        when(agent.isActive()).thenReturn(false);

        UserAccount account =
                createAccount(UserRole.DELIVERY_AGENT);

        account.setDeliveryAgent(agent);

        mockAccount(account);

        assertThrows(
                BadCredentialsException.class,
                () -> service.authenticate(
                        createRequest(EMAIL, PASSWORD)));
    }


    // 10. Reject Invalid Role Association

    @Test
    void shouldRejectInvalidRoleAssociation() {

        mockAccount(createAccount(UserRole.CUSTOMER));

        assertThrows(
                BadCredentialsException.class,
                () -> service.authenticate(
                        createRequest(EMAIL, PASSWORD)));
    }


    // 11. Normalize Login Email

    @Test
    void shouldNormalizeLoginEmail() {

        mockAccount(createAccount(UserRole.ADMIN));

        AccountPrincipal principal =
                service.authenticate(
                        createRequest(
                                "  ACCOUNT@EXAMPLE.COM  ",
                                PASSWORD));

        assertEquals(EMAIL, principal.getUsername());

        verify(repository)
                .findWithProfilesByEmailIgnoreCase(EMAIL);
    }


    // 12. Reject Oversized ASCII Password

    @Test
    void shouldRejectOversizedAsciiPassword() {

        assertThrows(
                BadCredentialsException.class,
                () -> service.authenticate(
                        createRequest(
                                EMAIL,
                                "a".repeat(73))));

        verifyNoInteractions(repository);
    }


    // 13. Reject Oversized Unicode Password

    @Test
    void shouldRejectOversizedUnicodePassword() {

        assertThrows(
                BadCredentialsException.class,
                () -> service.authenticate(
                        createRequest(
                                EMAIL,
                                "\u00E9".repeat(37))));

        verifyNoInteractions(repository);
    }


    // 14. Reject Null Password

    @Test
    void shouldRejectNullPassword() {

        assertThrows(
                BadCredentialsException.class,
                () -> service.authenticate(
                        createRequest(EMAIL, null)));

        verifyNoInteractions(repository);
    }


    // 15. Reject Blank Email

    @Test
    void shouldRejectBlankEmail() {

        assertThrows(
                BadCredentialsException.class,
                () -> service.authenticate(
                        createRequest("   ", PASSWORD)));

        verifyNoInteractions(repository);
    }


    // 16. Erase Password Hash After Authentication

    @Test
    void shouldErasePasswordHashAfterAuthentication() {

        mockAccount(createAccount(UserRole.ADMIN));

        AccountPrincipal principal =
                service.authenticate(
                        createRequest(EMAIL, PASSWORD));

        assertNull(principal.getPassword());
    }


    // 17. Preserve Mandatory Password Change Flag

    @Test
    void shouldPreservePasswordChangeRequirement() {

        mockAccount(createAccount(UserRole.ADMIN));

        AccountPrincipal principal =
                service.authenticate(
                        createRequest(EMAIL, PASSWORD));

        assertTrue(
                principal.isPasswordChangeRequired());
    }


    // 18. Preserve Token Version

    @Test
    void shouldPreserveTokenVersion() {

        mockAccount(createAccount(UserRole.ADMIN));

        AccountPrincipal principal =
                service.authenticate(
                        createRequest(EMAIL, PASSWORD));

        assertEquals(2L, principal.getTokenVersion());
    }


    // 19. Preserve Password Whitespace

    @Test
    void shouldPreservePasswordWhitespace() {

        UserAccount account =
                createAccount(UserRole.ADMIN);

        String password = " Courier Test Password ";

        account.setPasswordHash(
                passwordEncoder.encode(password));

        mockAccount(account);

        assertDoesNotThrow(
                () -> service.authenticate(
                        createRequest(EMAIL, password)));

        assertThrows(
                BadCredentialsException.class,
                () -> service.authenticate(
                        createRequest(
                                EMAIL,
                                password.trim())));
    }


    // 20. Reject Null Login Request

    @Test
    void shouldRejectNullLoginRequest() {

        assertThrows(
                BadCredentialsException.class,
                () -> service.authenticate(null));

        verifyNoInteractions(repository);
    }
}