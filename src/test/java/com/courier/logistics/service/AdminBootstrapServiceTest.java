package com.courier.logistics.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.courier.logistics.entity.UserAccount;
import com.courier.logistics.enums.UserRole;
import com.courier.logistics.repository.*;
import com.courier.logistics.security.PasswordPolicy;

class AdminBootstrapServiceTest {

    private UserAccountRepository repository;
    private SecurityLockRepository lockRepository;
    private PasswordPolicy passwordPolicy;

    private AdminBootstrapService service;

    private static final String PASSWORD =
            "Bootstrap Test Password";

    @BeforeEach
    void setUp() {

        repository = mock(UserAccountRepository.class);

        lockRepository = mock(SecurityLockRepository.class);

        passwordPolicy = mock(PasswordPolicy.class);

        service = new AdminBootstrapService(
                repository,
                lockRepository,
                passwordPolicy);
    }


    @Test
    void shouldCreateInitialAdministrator() {

        when(passwordPolicy.encodePassword(PASSWORD))
                .thenReturn("{bcrypt}test-hash");

        assertTrue(service.bootstrapAdministrator(
                "  ADMIN@EXAMPLE.COM  ",
                PASSWORD));

        ArgumentCaptor<UserAccount> captor =
                ArgumentCaptor.forClass(UserAccount.class);

        verify(repository).saveAndFlush(captor.capture());

        UserAccount account = captor.getValue();

        assertEquals("admin@example.com", account.getEmail());
        assertEquals(UserRole.ADMIN, account.getRole());
        assertEquals("{bcrypt}test-hash", account.getPasswordHash());

        assertTrue(account.isActive());
        assertTrue(account.isPasswordChangeRequired());

        assertEquals(0L, account.getTokenVersion());

        assertNull(account.getCustomer());
        assertNull(account.getDeliveryAgent());

        verify(lockRepository).lockAccountManagement();
    }


    @Test
    void shouldSkipExistingActiveAdministrator() {

        when(repository.countByRoleAndActiveTrue(
                UserRole.ADMIN)).thenReturn(1L);

        assertFalse(service.bootstrapAdministrator(
                "admin@example.com", PASSWORD));

        verify(repository, never())
                .saveAndFlush(any(UserAccount.class));
    }


    @Test
    void shouldRejectBootstrapWhenAccountsAlreadyExist() {

        when(repository.count()).thenReturn(1L);

        assertThrows(
                IllegalStateException.class,
                () -> service.bootstrapAdministrator(
                        "admin@example.com", PASSWORD));

        verify(repository, never())
                .saveAndFlush(any(UserAccount.class));
    }


    @Test
    void shouldRejectInvalidBootstrapEmail() {

        assertThrows(
                IllegalStateException.class,
                () -> service.bootstrapAdministrator(
                        "invalid-email", PASSWORD));

        verify(repository, never())
                .saveAndFlush(any(UserAccount.class));
    }
}