package com.courier.logistics.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

import com.courier.logistics.dto.AccountCreateRequest;
import com.courier.logistics.dto.AccountPasswordResetRequest;
import com.courier.logistics.entity.UserAccount;
import com.courier.logistics.enums.UserRole;
import com.courier.logistics.exception.*;
import com.courier.logistics.repository.*;
import com.courier.logistics.security.*;

class AccountManagementServiceTest {

    private UserAccountRepository repository;
    private SecurityLockRepository lockRepository;
    private PasswordPolicy passwordPolicy;

    private AccountManagementService service;
    private AccountPrincipal adminPrincipal;
    private UserAccount administrator;

    @BeforeEach
    void setUp() {

        repository = mock(UserAccountRepository.class);

        lockRepository = mock(SecurityLockRepository.class);

        passwordPolicy = mock(PasswordPolicy.class);

        service = new AccountManagementService(
                repository,
                mock(CustomerRepository.class),
                mock(DeliveryAgentRepository.class),
                lockRepository,
                passwordPolicy);

        administrator = new UserAccount();
        administrator.setId(1L);
        administrator.setEmail("admin@example.com");
        administrator.setRole(UserRole.ADMIN);
        administrator.setActive(true);
        administrator.setPasswordChangeRequired(false);
        administrator.setTokenVersion(0L);

        adminPrincipal = new AccountPrincipal(
                1L,
                "admin@example.com",
                null,
                UserRole.ADMIN,
                true,
                false,
                0L,
                null,
                null);

        when(repository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(administrator));

        when(repository.findById(1L))
                .thenReturn(Optional.of(administrator));
    }


    @Test
    void shouldRejectUnauthorizedRole() {

        AccountPrincipal customer = new AccountPrincipal(
                2L,
                "customer@example.com",
                null,
                UserRole.CUSTOMER,
                true,
                false,
                0L,
                1L,
                null);

        assertThrows(
                AccessDeniedException.class,
                () -> service.getAccountById(1L, customer));
    }


    @Test
    void shouldRejectRevokedAdministratorCredentials() {

        administrator.setTokenVersion(1L);

        assertThrows(
                BadCredentialsException.class,
                () -> service.getAccountById(
                        1L, adminPrincipal));
    }


    @Test
    void shouldRejectInvalidRoleAssociation() {

        AccountCreateRequest request =
                new AccountCreateRequest();

        request.setEmail("customer@example.com");
        request.setRole(UserRole.CUSTOMER);

        assertThrows(
                InvalidAccountRequestException.class,
                () -> service.createAccount(
                        request, adminPrincipal));

        verify(repository, never())
                .saveAndFlush(any(UserAccount.class));
    }


    @Test
    void shouldRejectAdministratorSelfDeactivation() {

        assertThrows(
                AccountConflictException.class,
                () -> service.deactivateAccount(
                        1L, adminPrincipal));

        assertTrue(administrator.isActive());

        verify(repository, never())
                .saveAndFlush(any(UserAccount.class));
    }


    @Test
    void shouldRejectSensitiveSortingField() {

        assertThrows(
                InvalidAccountRequestException.class,
                () -> service.getAllAccounts(
                        0, 10,
                        "passwordHash",
                        "asc",
                        adminPrincipal));
    }


    @Test
    void shouldRejectAdministratorSelfPasswordReset() {

        assertThrows(
                AccountConflictException.class,
                () -> service.resetPassword(
                        1L,
                        new AccountPasswordResetRequest(),
                        adminPrincipal));

        verify(repository, never())
                .saveAndFlush(any(UserAccount.class));
    }
}