package com.courier.logistics.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.courier.logistics.dto.ShipmentAgentUpdateRequest;
import com.courier.logistics.entity.UserAccount;
import com.courier.logistics.enums.PaymentMethod;
import com.courier.logistics.enums.UserRole;
import com.courier.logistics.repository.UserAccountRepository;
import com.jayway.jsonpath.JsonPath;

@TestPropertySource(properties = "courier.payment.simulation.enabled=true")
class BusinessAuthorizationIntegrationTest extends IntegrationTestSupport {

    private static final String PASSWORD = "TestOnly!Password-2026";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;
    private Long administratorId;
    private String administratorEmail;

    @BeforeEach
    void prepareHttpSecurity() {

        assertEquals("courier_logistics_test_db",
                jdbcTemplate.queryForObject("SELECT DATABASE()", String.class));

        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // Linked account fixtures are removed by IntegrationTestSupport.
    // Only the optional administrator fixture needs its own cleanup.

    @AfterEach
    void removeAdministratorFixture() {

        if (administratorId != null) {

            jdbcTemplate.update(
                    "DELETE FROM user_accounts WHERE id = ? AND email = ?",
                    administratorId, administratorEmail);
        }
    }

    private UserAccount createAccount(UserRole role, Long profileId) {

        UserAccount account = new UserAccount();
        account.setEmail("ownership-" + UUID.randomUUID() + "@security.test");
        account.setPasswordHash(passwordEncoder.encode(PASSWORD));
        account.setRole(role);
        account.setActive(true);
        account.setPasswordChangeRequired(false);
        account.setTokenVersion(0L);

        if (role == UserRole.CUSTOMER) {
            account.setCustomer(customerRepository.findById(profileId).orElseThrow());
        } else if (role == UserRole.DELIVERY_AGENT) {
            account.setDeliveryAgent(deliveryAgentRepository.findById(profileId).orElseThrow());
        }

        UserAccount saved = userAccountRepository.saveAndFlush(account);

        if (role == UserRole.ADMIN) {
            administratorId = saved.getId();
            administratorEmail = saved.getEmail();
        }

        return saved;
    }

    private String login(UserAccount account) throws Exception {

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(account.getEmail(), PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn();

        return "Bearer " + JsonPath.<String>read(
                result.getResponse().getContentAsString(),
                "$.data.accessToken");
    }

    private String customerToken() throws Exception {
        return login(createAccount(UserRole.CUSTOMER, customerId));
    }

    private String agentToken() throws Exception {
        return login(createAccount(UserRole.DELIVERY_AGENT, agentId));
    }

    private record Fixture(Long shipmentId, String trackingNo,
            Long packageId, Long paymentId, Long historyId) {}

    private Fixture fixture(Long id) {

        String trackingNo = jdbcTemplate.queryForObject(
                "SELECT tracking_no FROM shipments WHERE id = ?",
                String.class, id);

        Long packageId = jdbcTemplate.queryForObject(
                "SELECT id FROM packages WHERE shipment_id = ?",
                Long.class, id);

        Long historyId = jdbcTemplate.queryForObject("""
                SELECT id FROM tracking_history
                WHERE shipment_id = ? ORDER BY id LIMIT 1
                """, Long.class, id);

        return new Fixture(id, trackingNo, packageId, getPaymentId(id), historyId);
    }

    private Fixture ownShipment() {
        return fixture(createCommittedShipment(PaymentMethod.UPI));
    }

    private Fixture foreignShipment() {
        return fixture(createCommittedShipment(
                createAdditionalCustomer(), createAdditionalAgent(),
                PaymentMethod.UPI));
    }

    private String statusBody(String status) {
        return """
                {"status":"%s","location":"Test City","remarks":"Security test"}
                """.formatted(status);
    }

    private void expectForbiddenReads(String token, String... routes)
            throws Exception {

        for (String route : routes) {
            mockMvc.perform(get(route).header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isForbidden());
        }
    }

    // 1. Customer profile ownership and restricted updates

    @Test
    void shouldRestrictCustomerProfileAccess() throws Exception {

        Long foreignId = createAdditionalCustomer();
        String token = customerToken();

        mockMvc.perform(get("/api/customers/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(customerId.intValue()));

        mockMvc.perform(get("/api/customers/{id}", foreignId)
                .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/customers/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Updated Security Customer","address":"Updated Test Address"}
                        """))
                .andExpect(status().isOk());

        assertEquals("Updated Security Customer",
                customerRepository.findById(customerId).orElseThrow().getName());

        mockMvc.perform(patch("/api/customers/{id}", foreignId)
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Unauthorized Change\"}"))
                .andExpect(status().isNotFound());

        String originalEmail = customerRepository.findById(customerId)
                .orElseThrow().getEmail();

        mockMvc.perform(patch("/api/customers/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"unauthorized-change@example.com\"}"))
                .andExpect(status().is4xxClientError());

        assertEquals(originalEmail,
                customerRepository.findById(customerId).orElseThrow().getEmail());

        expectForbiddenReads(token, "/api/customers", "/api/delivery-agents",
                "/api/warehouses", "/api/shipments/pagination",
                "/api/payments/page", "/api/tracking-history/page");

        mockMvc.perform(delete("/api/customers/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden());
    }

    // 2. Delivery agent profile ownership and staff-only rating

    @Test
    void shouldRestrictDeliveryAgentProfileAccess() throws Exception {

        Long foreignId = createAdditionalAgent();
        String token = agentToken();

        mockMvc.perform(get("/api/delivery-agents/{id}", agentId)
                .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(agentId.intValue()));

        mockMvc.perform(get("/api/delivery-agents/{id}", foreignId)
                .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/delivery-agents/{id}", agentId)
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Updated Security Agent\"}"))
                .andExpect(status().isOk());

        assertEquals("Updated Security Agent",
                deliveryAgentRepository.findById(agentId).orElseThrow().getName());

        mockMvc.perform(patch("/api/delivery-agents/{id}/availability", foreignId)
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"availabilityStatus\":false}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/delivery-agents/{id}/rating", agentId)
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":5.0}"))
                .andExpect(status().isForbidden());

        expectForbiddenReads(token, "/api/customers",
                "/api/delivery-agents/sort-by-rating", "/api/warehouses",
                "/api/shipments", "/api/payments");
    }

    // 3. Customer shipment ownership

    @Test
    void shouldRestrictCustomerShipmentReads() throws Exception {

        Fixture own = ownShipment();
        Fixture other = foreignShipment();
        String token = customerToken();

        for (String route : List.of(
                "/api/shipments/" + own.shipmentId(),
                "/api/shipments/tracking/" + own.trackingNo(),
                "/api/shipments/customer/" + customerId)) {

            mockMvc.perform(get(route).header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isOk());
        }

        for (String route : List.of(
                "/api/shipments/" + other.shipmentId(),
                "/api/shipments/tracking/" + other.trackingNo())) {

            mockMvc.perform(get(route).header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isNotFound());
        }

        Long foreignCustomerId = jdbcTemplate.queryForObject(
                "SELECT customer_id FROM shipments WHERE id = ?",
                Long.class, other.shipmentId());

        mockMvc.perform(get("/api/shipments/customer/{id}", foreignCustomerId)
                .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());

        expectForbiddenReads(token, "/api/shipments", "/api/shipments/status/ORDER_PLACED",
                "/api/shipments/agent/" + agentId);
    }

    // 4. Agent shipment ownership and response privacy

    @Test
    void shouldRestrictAgentShipmentReadsAndPaymentData() throws Exception {

        Fixture own = ownShipment();
        Fixture other = foreignShipment();
        String token = agentToken();

        mockMvc.perform(get("/api/shipments/{id}", own.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.payment").doesNotExist())
                .andExpect(jsonPath("$.data.customerName").doesNotExist())
                .andExpect(jsonPath("$.data.customerId").doesNotExist())
                .andExpect(jsonPath("$.data.senderContact").value("9876543210"));

        mockMvc.perform(get("/api/shipments/tracking/{tracking}", own.trackingNo())
                .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.payment").doesNotExist());

        mockMvc.perform(get("/api/shipments/agent/{id}", agentId)
                .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].payment").doesNotExist());

        mockMvc.perform(get("/api/shipments/{id}", other.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/shipments/tracking/{tracking}", other.trackingNo())
                .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());
    }

    // 5. Customer cancellation ownership and transactional side effects

    @Test
    void shouldAllowOnlyOwnedEligibleShipmentCancellation() throws Exception {

        Fixture own = ownShipment();
        Fixture other = foreignShipment();
        String token = customerToken();

        String body = """
                {"cancellationReason":"Security test cancellation","location":"Test City"}
                """;

        mockMvc.perform(patch("/api/shipments/{id}/cancel", other.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound());

        assertShipmentStatus(other.shipmentId(), "ORDER_PLACED");

        mockMvc.perform(patch("/api/shipments/{id}/status", own.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(statusBody("PICKUP_SCHEDULED")))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/shipments/{id}/cancel", own.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        assertShipmentStatus(own.shipmentId(), "CANCELLED");
        assertPaymentStatus(own.shipmentId(), "CANCELLED");
        assertAgentAvailability(true);
    }

    // 6. Agent status transition authorization

    @Test
    void shouldRestrictAgentShipmentStatusTransitions() throws Exception {

        Fixture own = ownShipment();
        Fixture other = foreignShipment();
        String token = agentToken();

        mockMvc.perform(patch("/api/shipments/{id}/status", own.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(statusBody("PICKUP_SCHEDULED")))
                .andExpect(status().isForbidden());

        assertShipmentStatus(own.shipmentId(), "ORDER_PLACED");

        updateStatus(own.shipmentId(), "PICKUP_SCHEDULED");
        updateStatus(other.shipmentId(), "PICKUP_SCHEDULED");

        mockMvc.perform(patch("/api/shipments/{id}/status", other.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(statusBody("PICKED_UP")))
                .andExpect(status().isNotFound());

        assertShipmentStatus(other.shipmentId(), "PICKUP_SCHEDULED");

        mockMvc.perform(patch("/api/shipments/{id}/status", own.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(statusBody("PICKED_UP")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.payment").doesNotExist());

        mockMvc.perform(patch("/api/shipments/{id}/status", own.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(statusBody("IN_WAREHOUSE")))
                .andExpect(status().isForbidden());

        assertShipmentStatus(own.shipmentId(), "PICKED_UP");
    }

    // 7. Former delivery agent loses access after reassignment

    @Test
    void shouldRemoveFormerAgentAccessAfterReassignment() throws Exception {

        Fixture own = ownShipment();
        String formerToken = agentToken();

        Long newAgentId = createAdditionalAgent();

        ShipmentAgentUpdateRequest request = new ShipmentAgentUpdateRequest();
        request.setDeliveryAgentId(newAgentId);
        request.setLocation("Test City");
        request.setRemarks("Security reassignment test");

        assertEquals(200, shipmentService
                .reassignDeliveryAgent(own.shipmentId(), request)
                .getStatusCode().value());

        mockMvc.perform(get("/api/shipments/{id}", own.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, formerToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/packages/shipment/{id}", own.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, formerToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/tracking-history/shipment/{id}", own.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, formerToken))
                .andExpect(status().isNotFound());

        String newToken = login(createAccount(UserRole.DELIVERY_AGENT, newAgentId));

        mockMvc.perform(get("/api/shipments/{id}", own.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, newToken))
                .andExpect(status().isOk());
    }

    // 8. Package ownership and delivery-agent privacy

    @Test
    void shouldRestrictPackageAccessAcrossRoles() throws Exception {

        Fixture own = ownShipment();
        Fixture other = foreignShipment();

        String customer = customerToken();
        String agent = agentToken();

        for (String token : List.of(customer, agent)) {

            mockMvc.perform(get("/api/packages/{id}", own.packageId())
                    .header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/packages/shipment/{id}", own.shipmentId())
                    .header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/api/packages/{id}", other.packageId())
                    .header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isNotFound());

            mockMvc.perform(get("/api/packages/shipment/{id}", other.shipmentId())
                    .header(HttpHeaders.AUTHORIZATION, token))
                    .andExpect(status().isNotFound());

            expectForbiddenReads(token, "/api/packages", "/api/packages/fragile/false");
        }

        mockMvc.perform(get("/api/packages/{id}", own.packageId())
                .header(HttpHeaders.AUTHORIZATION, agent))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.description").doesNotExist());
    }

    // 9. Payment ownership, opt-in simulation and agent denial

    @Test
    void shouldRestrictPaymentReadsAndSimulatedProcessing() throws Exception {

        Fixture own = ownShipment();
        Fixture other = foreignShipment();
        String customer = customerToken();
        String agent = agentToken();

        mockMvc.perform(get("/api/payments/{id}", own.paymentId())
                .header(HttpHeaders.AUTHORIZATION, customer))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/payments/shipment/{id}", own.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, customer))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/payments/{id}", other.paymentId())
                .header(HttpHeaders.AUTHORIZATION, customer))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/payments/shipment/{id}", other.shipmentId())
                .header(HttpHeaders.AUTHORIZATION, customer))
                .andExpect(status().isNotFound());

        expectForbiddenReads(agent, "/api/payments/" + own.paymentId(),
                "/api/payments/shipment/" + own.shipmentId());

        String body = "{\"successful\":true}";

        mockMvc.perform(patch("/api/payments/{id}/process", other.paymentId())
                .header(HttpHeaders.AUTHORIZATION, customer)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/payments/{id}/process", own.paymentId())
                .header(HttpHeaders.AUTHORIZATION, agent)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());

        assertPaymentStatus(other.shipmentId(), "PENDING");
        assertPaymentStatus(own.shipmentId(), "PENDING");

        mockMvc.perform(patch("/api/payments/{id}/process", own.paymentId())
                .header(HttpHeaders.AUTHORIZATION, customer)
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        assertPaymentStatus(own.shipmentId(), "SUCCESS");
    }

    // 10. Tracking history ownership and private data redaction

    @Test
    void shouldRestrictTrackingHistoryAccessAcrossRoles() throws Exception {

        Fixture own = ownShipment();
        Fixture other = foreignShipment();

        String customer = customerToken();
        String agent = agentToken();

        for (String token : List.of(customer, agent)) {

            for (String route : List.of(
                    "/api/tracking-history/" + own.historyId(),
                    "/api/tracking-history/shipment/" + own.shipmentId(),
                    "/api/tracking-history/tracking-number/" + own.trackingNo())) {

                mockMvc.perform(get(route).header(HttpHeaders.AUTHORIZATION, token))
                        .andExpect(status().isOk());
            }

            for (String route : List.of(
                    "/api/tracking-history/" + other.historyId(),
                    "/api/tracking-history/shipment/" + other.shipmentId(),
                    "/api/tracking-history/tracking-number/" + other.trackingNo())) {

                mockMvc.perform(get(route).header(HttpHeaders.AUTHORIZATION, token))
                        .andExpect(status().isNotFound());
            }

            expectForbiddenReads(token, "/api/tracking-history",
                    "/api/tracking-history/page");
        }

        mockMvc.perform(get("/api/tracking-history/{id}", own.historyId())
                .header(HttpHeaders.AUTHORIZATION, agent))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.remarks").doesNotExist())
                .andExpect(jsonPath("$.data.location").doesNotExist());
    }

    // 11. Public tracking response has an explicit privacy whitelist

    @Test
    void shouldExposeOnlyPublicTrackingFields() throws Exception {

        Fixture own = ownShipment();

        MvcResult result = mockMvc.perform(
                get("/api/public/tracking/{tracking}", own.trackingNo()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.trackingNo").value(own.trackingNo()))
                .andExpect(jsonPath("$.data.status").value("ORDER_PLACED"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn();

        String body = result.getResponse().getContentAsString();

        Map<String, Object> data = JsonPath.read(body, "$.data");

        assertEquals(Set.of("trackingNo", "status", "estimatedDeliveryDate",
                "milestones", "lastUpdatedAt"), data.keySet());

        List<Map<String, Object>> milestones = JsonPath.read(body, "$.data.milestones");

        assertFalse(milestones.isEmpty());

        for (Map<String, Object> milestone : milestones) {
            assertEquals(Set.of("status", "eventTimestamp"), milestone.keySet());
        }
    }

    // 12. Public tracking burst limit (isolated test IP)

    @Test
    void shouldRateLimitPublicTrackingRequests() throws Exception {

        for (int i = 0; i < 30; i++) {

            mockMvc.perform(get("/api/public/tracking/INVALID")
                    .with(request -> {
                        request.setRemoteAddr("203.0.113.101");
                        return request;
                    }))
                    .andExpect(status().isNotFound());
        }

        mockMvc.perform(get("/api/public/tracking/INVALID")
                .with(request -> {
                    request.setRemoteAddr("203.0.113.101");
                    return request;
                }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"));
    }

    // 13. Profile soft deletion revokes a linked account and its JWT

    @Test
    void shouldRevokeCustomerTokenOnProfileDeactivation() throws Exception {

        UserAccount customer = createAccount(UserRole.CUSTOMER, customerId);
        String token = login(customer);

        String admin = login(createAccount(UserRole.ADMIN, null));

        mockMvc.perform(delete("/api/customers/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk());

        UserAccount updated = userAccountRepository.findById(customer.getId())
                .orElseThrow();

        assertFalse(updated.isActive());
        assertTrue(updated.getTokenVersion() > 0L);

        mockMvc.perform(get("/api/auth/me")
                .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/customers/{id}", customerId)
                .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isUnauthorized());
    }
}
