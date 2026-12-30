package com.courier.logistics.integration;

import static org.junit.jupiter.api.Assertions.*;

import static org.springframework.security.test.web.servlet.setup
        .SecurityMockMvcConfigurers.springSecurity;

import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.*;

import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ActiveProfiles;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.courier.logistics.config.JwtProperties;
import com.courier.logistics.entity.UserAccount;
import com.courier.logistics.enums.UserRole;
import com.courier.logistics.repository.UserAccountRepository;

import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@Rollback
class AuthenticationSecurityIntegrationTest {

    private static final String TEST_PASSWORD =
            "TestOnly!Password-2026";

    private static final String NEW_PASSWORD =
            "NewTestOnly!Password-2026";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {

        // Prevent tests from modifying the development database.

        String database = jdbcTemplate.queryForObject(
                "SELECT DATABASE()",
                String.class);

        assertEquals(
                "courier_logistics_test_db",
                database);

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // Test 1 - Public Health Endpoint

    @Test
    void shouldAllowPublicHealthEndpoint() throws Exception {

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }

    // Test 2 - Login and Get Authenticated User

    @Test
    void shouldLoginAndRetrieveAuthenticatedUser()
            throws Exception {

        UserAccount account =
                createAccount(UserRole.ADMIN, false);

        String token = login(account, TEST_PASSWORD);

        mockMvc.perform(get("/api/auth/me")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(token)))

                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email")
                        .value(account.getEmail()))
                .andExpect(jsonPath("$.data.role")
                        .value("ADMIN"))
                .andExpect(jsonPath("$.data.passwordHash")
                        .doesNotExist());
    }

    // Test 3 - Invalid Login Credentials

    @Test
    void shouldRejectInvalidLoginCredentials()
            throws Exception {

        UserAccount account =
                createAccount(UserRole.ADMIN, false);

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody(
                        account.getEmail(),
                        "IncorrectPassword!2026")))

                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    // Test 4 - Missing Bearer Token

    @Test
    void shouldRejectRequestsWithoutToken()
            throws Exception {

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/accounts"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isUnauthorized());
    }

    // Test 5 - Malformed Bearer Token

    @Test
    void shouldRejectMalformedBearerToken()
            throws Exception {

        mockMvc.perform(get("/api/auth/me")
                .header(HttpHeaders.AUTHORIZATION,
                        "Bearer invalid.jwt.token"))

                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message")
                        .value("Authentication failed"));
    }

    // Test 6 - Authorized Administrator

    @Test
    void shouldAllowAdministratorAccountManagement()
            throws Exception {

        UserAccount account =
                createAccount(UserRole.ADMIN, false);

        String token = login(account, TEST_PASSWORD);

        mockMvc.perform(get("/api/accounts")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(token)))

                .andExpect(status().isOk());

        mockMvc.perform(get("/api/accounts/{id}",
                        account.getId())
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(token)))

                .andExpect(status().isOk());
    }

    // Test 7 - Non-Administrator Access Denied

    @Test
    void shouldRejectNonAdministratorAccountManagement()
            throws Exception {

        UserAccount account =
                createAccount(
                        UserRole.OPERATIONS_MANAGER, false);

        String token = login(account, TEST_PASSWORD);

        mockMvc.perform(get("/api/accounts")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(token)))

                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(post("/api/accounts")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))

                .andExpect(status().isForbidden());

        mockMvc.perform(patch(
                        "/api/accounts/{id}/deactivate",
                        account.getId())
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(token)))

                .andExpect(status().isForbidden());
    }

    // Test 8 - Mandatory Password Change Restriction

    @Test
    void shouldRestrictAccountRequiringPasswordChange()
            throws Exception {

        UserAccount account =
                createAccount(UserRole.ADMIN, true);

        String token = login(account, TEST_PASSWORD);

        mockMvc.perform(get("/api/auth/me")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(token)))

                .andExpect(status().isOk())
                .andExpect(jsonPath(
                        "$.data.passwordChangeRequired")
                        .value(true));

        mockMvc.perform(get("/api/accounts")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(token)))

                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/auth/logout")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(token)))

                .andExpect(status().isOk());
    }

    // Test 9 - Password Change and Token Revocation

    @Test
    void shouldChangePasswordAndRevokePreviousToken()
            throws Exception {

        UserAccount account =
                createAccount(UserRole.ADMIN, true);

        String oldToken = login(account, TEST_PASSWORD);

        String requestBody = """
                {
                    "currentPassword": "%s",
                    "newPassword": "%s",
                    "confirmPassword": "%s"
                }
                """.formatted(
                        TEST_PASSWORD,
                        NEW_PASSWORD,
                        NEW_PASSWORD);

        mockMvc.perform(patch("/api/auth/change-password")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(oldToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))

                .andExpect(status().isOk());

        // Previous token must no longer work.

        mockMvc.perform(get("/api/auth/me")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(oldToken)))

                .andExpect(status().isUnauthorized());

        // Login with the new password.

        String newToken = login(account, NEW_PASSWORD);

        mockMvc.perform(get("/api/auth/me")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(newToken)))

                .andExpect(status().isOk())
                .andExpect(jsonPath(
                        "$.data.passwordChangeRequired")
                        .value(false));

        mockMvc.perform(get("/api/accounts")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(newToken)))

                .andExpect(status().isOk());
    }

    // Test 10 - Logout Revokes All Existing Tokens

    @Test
    void shouldRevokeAllExistingTokensAfterLogout()
            throws Exception {

        UserAccount account =
                createAccount(UserRole.ADMIN, false);

        String firstToken = login(account, TEST_PASSWORD);
        String secondToken = login(account, TEST_PASSWORD);

        assertNotEquals(firstToken, secondToken);

        mockMvc.perform(post("/api/auth/logout")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(firstToken)))

                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(firstToken)))

                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(secondToken)))

                .andExpect(status().isUnauthorized());
    }

    // Test 11 - Inactive Account Token Rejection

    @Test
    void shouldRejectTokenOfInactiveAccount()
            throws Exception {

        UserAccount account =
                createAccount(UserRole.ADMIN, false);

        String token = login(account, TEST_PASSWORD);

        account.setActive(false);

        userAccountRepository.saveAndFlush(account);

        mockMvc.perform(get("/api/auth/me")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(token)))

                .andExpect(status().isUnauthorized());
    }

    // Test 12 - Fail-Closed Endpoint Security

    @Test
    void shouldDenyUnconfiguredEndpoints()
            throws Exception {

        UserAccount account =
                createAccount(UserRole.ADMIN, false);

        String token = login(account, TEST_PASSWORD);

        // Unknown endpoints must be denied even to administrators.
        mockMvc.perform(get("/api/unknown-endpoint")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/shipments/1/unknown-action")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden());

        // Known paths must not authorize unconfigured HTTP methods.
        mockMvc.perform(put("/api/shipments/1")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/public/tracking/INVALID")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden());
    }

    // Test 13 - Expired Bearer Token

    @Test
    void shouldRejectExpiredBearerToken()
            throws Exception {

        UserAccount account =
                createAccount(UserRole.ADMIN, false);

        Instant issuedAt = Instant.now()
                .minusSeconds(1000)
                .truncatedTo(ChronoUnit.SECONDS);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(jwtProperties.getIssuer())
                .subject(account.getId().toString())
                .audience(List.of(
                        jwtProperties.getAudience()))
                .issuedAt(issuedAt)
                .notBefore(issuedAt)
                .expiresAt(issuedAt.plusSeconds(900))
                .id(UUID.randomUUID().toString())
                .claim("token_version",
                        account.getTokenVersion())
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .type("JWT")
                .build();

        String expiredToken = jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims))
                .getTokenValue();

        mockMvc.perform(get("/api/auth/me")
                .header(HttpHeaders.AUTHORIZATION,
                        bearer(expiredToken)))

                .andExpect(status().isUnauthorized());
    }

    // Test 14 - Administrator Business Endpoint Access

    @Test
    void shouldAllowAdministratorShipmentListing() throws Exception {

        UserAccount account =
                createAccount(UserRole.ADMIN, false);

        String token = login(account, TEST_PASSWORD);

        mockMvc.perform(get("/api/shipments")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200));

        mockMvc.perform(get("/actuator/info")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());
    }


    // Test 15 - Operations Manager Business Endpoint Access

    @Test
    void shouldAllowOperationsManagerShipmentListing() throws Exception {

        UserAccount account =
                createAccount(UserRole.OPERATIONS_MANAGER, false);

        String token = login(account, TEST_PASSWORD);

        mockMvc.perform(get("/api/shipments")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200));

        mockMvc.perform(get("/actuator/info")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden());
    }


    // Test 16 - Anonymous Business Endpoint Access

    @Test
    void shouldRejectAnonymousBusinessRequests() throws Exception {

        for (String endpoint : List.of(
                "/api/customers",
                "/api/delivery-agents",
                "/api/warehouses",
                "/api/shipments",
                "/api/packages",
                "/api/payments",
                "/api/tracking-history",
                "/actuator/info")) {

            mockMvc.perform(get(endpoint))
                    .andExpect(status().isUnauthorized());
        }
    }


    // Test 17 - Public Tracking Without Bearer Token

    @Test
    void shouldAllowPublicTrackingWithoutAuthentication() throws Exception {

        // An invalid tracking number cannot match an existing shipment.
        // A generic 404 from the controller confirms the route is public.
        mockMvc.perform(get("/api/public/tracking/INVALID"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.statusCode").value(404))
                .andExpect(jsonPath("$.message")
                        .value("Tracking information not found"))
                .andExpect(header().string(
                        HttpHeaders.CACHE_CONTROL, "no-store"));

        // The existing full private shipment-tracking API remains protected.
        mockMvc.perform(get("/api/shipments/tracking/INVALID"))
                .andExpect(status().isUnauthorized());
    }


    // Test 18 - Mandatory Password Change Blocks Business Operations

    @Test
    void shouldRejectBusinessRequestsBeforePasswordChange() throws Exception {

        UserAccount account =
                createAccount(UserRole.ADMIN, true);

        String token = login(account, TEST_PASSWORD);

        for (String endpoint : List.of(
                "/api/customers",
                "/api/delivery-agents",
                "/api/warehouses",
                "/api/shipments",
                "/api/packages",
                "/api/payments",
                "/api/tracking-history")) {

            mockMvc.perform(get(endpoint)
                    .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                    .andExpect(status().isForbidden());
        }
    }


    // =====================================================
    // REUSABLE TEST HELPERS
    // =====================================================

    private UserAccount createAccount(
            UserRole role,
            boolean passwordChangeRequired) {

        UserAccount account = new UserAccount();

        account.setEmail(
                UUID.randomUUID() + "@security.test");

        account.setPasswordHash(
                passwordEncoder.encode(TEST_PASSWORD));

        account.setRole(role);
        account.setActive(true);
        account.setPasswordChangeRequired(
                passwordChangeRequired);
        account.setTokenVersion(0L);

        return userAccountRepository.saveAndFlush(account);
    }

    private String login(
            UserAccount account,
            String password) throws Exception {

        MvcResult result = mockMvc.perform(
                post("/api/auth/login")

                .contentType(MediaType.APPLICATION_JSON)

                .content(loginBody(
                        account.getEmail(),
                        password)))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.data.accessToken")
                        .isNotEmpty())

                .andExpect(jsonPath("$.data.tokenType")
                        .value("Bearer"))

                .andExpect(jsonPath("$.data.expiresIn")
                        .value(900))

                .andReturn();

        return JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.data.accessToken");
    }

    private String loginBody(
            String email,
            String password) {

        return """
                {
                    "email": "%s",
                    "password": "%s"
                }
                """.formatted(email, password);
    }

    private String bearer(String token) {

        return "Bearer " + token;
    }
}