package com.courier.logistics.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import com.courier.logistics.config.JwtConfig;
import com.courier.logistics.config.JwtProperties;
import com.courier.logistics.entity.Customer;
import com.courier.logistics.entity.UserAccount;
import com.courier.logistics.enums.UserRole;
import com.courier.logistics.repository.UserAccountRepository;

class JwtServiceTest {

    private static final Long ACCOUNT_ID = 42L;
    private static final String ISSUER = "test-issuer";
    private static final String AUDIENCE = "test-api";
    private static final long TOKEN_VERSION = 0L;

    private UserAccountRepository repository;

    private JwtEncoder jwtEncoder;
    private JwtDecoder jwtDecoder;
    private JwtService jwtService;

    @BeforeEach
    void setUp() {

        repository = mock(UserAccountRepository.class);

        JwtProperties properties = createProperties();

        JwtConfig config = new JwtConfig(properties);

        jwtEncoder = config.jwtEncoder();
        jwtDecoder = config.jwtDecoder();

        CustomUserDetailsService userDetailsService =
                new CustomUserDetailsService(repository);

        jwtService = new JwtService(
                jwtEncoder,
                jwtDecoder,
                properties,
                userDetailsService);
    }

    // Test 1 - Valid Token Generation and Authentication

    @Test
    void shouldGenerateAndValidateAccessToken() {

        UserAccount account = createAccount();

        when(repository.findWithProfilesById(ACCOUNT_ID))
                .thenReturn(Optional.of(account));

        Jwt token = jwtService.generateAccessToken(
                createPrincipal());

        Jwt decoded = jwtDecoder.decode(
                token.getTokenValue());

        assertEquals(ACCOUNT_ID.toString(),
                decoded.getSubject());

        assertEquals(ISSUER,
                decoded.getClaimAsString("iss"));

        assertEquals(List.of(AUDIENCE),
                decoded.getAudience());

        assertEquals(900,
                decoded.getExpiresAt().getEpochSecond()
                - decoded.getIssuedAt().getEpochSecond());

        assertFalse(
                decoded.getClaims().containsKey("passwordHash"));

        AccountPrincipal principal =
                jwtService.validateAccessToken(
                        token.getTokenValue());

        assertEquals(ACCOUNT_ID, principal.getAccountId());
        assertEquals(UserRole.ADMIN, principal.getRole());
        assertEquals(TOKEN_VERSION, principal.getTokenVersion());
        assertNull(principal.getPassword());

        verify(repository).findWithProfilesById(ACCOUNT_ID);
    }

    // Test 2 - Mandatory Password Change Account

    @Test
    void shouldAuthenticateAccountRequiringPasswordChange() {

        UserAccount account = createAccount();

        account.setPasswordChangeRequired(true);

        when(repository.findWithProfilesById(ACCOUNT_ID))
                .thenReturn(Optional.of(account));

        Jwt token = jwtService.generateAccessToken(
                createPrincipal());

        AccountPrincipal principal =
                jwtService.validateAccessToken(
                        token.getTokenValue());

        assertTrue(principal.isPasswordChangeRequired());
    }

    // Test 3 - Revoked Token

    @Test
    void shouldRejectRevokedToken() {

        UserAccount account = createAccount();

        account.setTokenVersion(1L);

        when(repository.findWithProfilesById(ACCOUNT_ID))
                .thenReturn(Optional.of(account));

        Jwt token = jwtService.generateAccessToken(
                createPrincipal());

        assertThrows(
                BadCredentialsException.class,
                () -> jwtService.validateAccessToken(
                        token.getTokenValue()));
    }

    // Test 4 - Inactive Account

    @Test
    void shouldRejectInactiveAccount() {

        UserAccount account = createAccount();

        account.setActive(false);

        when(repository.findWithProfilesById(ACCOUNT_ID))
                .thenReturn(Optional.of(account));

        Jwt token = jwtService.generateAccessToken(
                createPrincipal());

        assertThrows(
                BadCredentialsException.class,
                () -> jwtService.validateAccessToken(
                        token.getTokenValue()));
    }

    // Test 5 - Account Not Found

    @Test
    void shouldRejectMissingAccount() {

        when(repository.findWithProfilesById(ACCOUNT_ID))
                .thenReturn(Optional.empty());

        Jwt token = jwtService.generateAccessToken(
                createPrincipal());

        assertThrows(
                BadCredentialsException.class,
                () -> jwtService.validateAccessToken(
                        token.getTokenValue()));
    }

    // Test 6 - Invalid Role Association

    @Test
    void shouldRejectInvalidRoleAssociation() {

        UserAccount account = createAccount();

        account.setRole(UserRole.CUSTOMER);

        when(repository.findWithProfilesById(ACCOUNT_ID))
                .thenReturn(Optional.of(account));

        Jwt token = jwtService.generateAccessToken(
                createPrincipal());

        assertThrows(
                BadCredentialsException.class,
                () -> jwtService.validateAccessToken(
                        token.getTokenValue()));
    }

    // Test 7 - Inactive Linked Customer

    @Test
    void shouldRejectInactiveLinkedCustomer() {

        UserAccount account = createAccount();

        Customer customer = mock(Customer.class);

        when(customer.isActive()).thenReturn(false);

        account.setRole(UserRole.CUSTOMER);
        account.setCustomer(customer);

        when(repository.findWithProfilesById(ACCOUNT_ID))
                .thenReturn(Optional.of(account));

        Jwt token = jwtService.generateAccessToken(
                createPrincipal());

        assertThrows(
                BadCredentialsException.class,
                () -> jwtService.validateAccessToken(
                        token.getTokenValue()));
    }

    // Test 8 - Invalid Signature

    @Test
    void shouldRejectTokenSignedWithDifferentKey() {

        JwtConfig differentConfig =
                new JwtConfig(createProperties());

        String token = createSignedToken(
                differentConfig.jwtEncoder(),
                ISSUER,
                AUDIENCE,
                Instant.now(),
                TOKEN_VERSION);

        assertThrows(
                BadCredentialsException.class,
                () -> jwtService.validateAccessToken(token));

        verifyNoInteractions(repository);
    }

    // Test 9 - Expired Token

    @Test
    void shouldRejectExpiredToken() {

        String token = createSignedToken(
                jwtEncoder,
                ISSUER,
                AUDIENCE,
                Instant.now().minusSeconds(1000),
                TOKEN_VERSION);

        assertThrows(
                BadCredentialsException.class,
                () -> jwtService.validateAccessToken(token));

        verifyNoInteractions(repository);
    }

    // Test 10 - Incorrect Issuer

    @Test
    void shouldRejectIncorrectIssuer() {

        String token = createSignedToken(
                jwtEncoder,
                "incorrect-issuer",
                AUDIENCE,
                Instant.now(),
                TOKEN_VERSION);

        assertThrows(
                BadCredentialsException.class,
                () -> jwtService.validateAccessToken(token));

        verifyNoInteractions(repository);
    }

    // Test 11 - Incorrect Audience

    @Test
    void shouldRejectIncorrectAudience() {

        String token = createSignedToken(
                jwtEncoder,
                ISSUER,
                "incorrect-audience",
                Instant.now(),
                TOKEN_VERSION);

        assertThrows(
                BadCredentialsException.class,
                () -> jwtService.validateAccessToken(token));

        verifyNoInteractions(repository);
    }

    // Test 12 - Missing Token Version

    @Test
    void shouldRejectMissingTokenVersion() {

        String token = createSignedToken(
                jwtEncoder,
                ISSUER,
                AUDIENCE,
                Instant.now(),
                null);

        assertThrows(
                BadCredentialsException.class,
                () -> jwtService.validateAccessToken(token));

        verifyNoInteractions(repository);
    }

    // Test 13 - Malformed Token

    @Test
    void shouldRejectMalformedToken() {

        assertThrows(
                BadCredentialsException.class,
                () -> jwtService.validateAccessToken(
                        "invalid.jwt.token"));

        verifyNoInteractions(repository);
    }

    // =====================================================
    // REUSABLE TEST HELPERS
    // =====================================================

    private JwtProperties createProperties() {

        byte[] key = new byte[32];

        new SecureRandom().nextBytes(key);

        JwtProperties properties = new JwtProperties();

        properties.setSecret(
                Base64.getEncoder().encodeToString(key));

        properties.setIssuer(ISSUER);
        properties.setAudience(AUDIENCE);
        properties.setAccessTokenExpirationSeconds(900);

        return properties;
    }

    private UserAccount createAccount() {

        UserAccount account = new UserAccount();

        account.setId(ACCOUNT_ID);
        account.setEmail("jwt-test@example.com");
        account.setPasswordHash("test-hash");
        account.setRole(UserRole.ADMIN);
        account.setActive(true);
        account.setPasswordChangeRequired(false);
        account.setTokenVersion(TOKEN_VERSION);

        return account;
    }

    private AccountPrincipal createPrincipal() {

        return new AccountPrincipal(
                ACCOUNT_ID,
                "jwt-test@example.com",
                null,
                UserRole.ADMIN,
                true,
                false,
                TOKEN_VERSION,
                null,
                null);
    }

    private String createSignedToken(
            JwtEncoder encoder,
            String issuer,
            String audience,
            Instant issuedAt,
            Long tokenVersion) {

        issuedAt = issuedAt.truncatedTo(
                ChronoUnit.SECONDS);

        JwtClaimsSet.Builder builder =
                JwtClaimsSet.builder()
                    .issuer(issuer)
                    .subject(ACCOUNT_ID.toString())
                    .audience(List.of(audience))
                    .issuedAt(issuedAt)
                    .notBefore(issuedAt)
                    .expiresAt(issuedAt.plusSeconds(900))
                    .id(UUID.randomUUID().toString());

        if (tokenVersion != null) {

            builder.claim(
                    "token_version", tokenVersion);
        }

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .type("JWT")
                .build();

        return encoder.encode(
                JwtEncoderParameters.from(
                        header, builder.build()))
                .getTokenValue();
    }
}