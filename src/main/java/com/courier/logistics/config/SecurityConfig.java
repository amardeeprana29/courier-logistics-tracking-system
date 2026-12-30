package com.courier.logistics.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

import com.courier.logistics.enums.UserRole;
import com.courier.logistics.security.BusinessAccessPolicy;
import com.courier.logistics.security.JwtAccountAuthenticationConverter;
import com.courier.logistics.security.LoginRateLimitFilter;
import com.courier.logistics.security.LoginRateLimiter;
import com.courier.logistics.security.SecurityErrorHandler;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtDecoder jwtDecoder,
            JwtAccountAuthenticationConverter jwtConverter,
            SecurityErrorHandler securityErrorHandler,
            BusinessAccessPolicy businessAccessPolicy,
            LoginRateLimiter loginRateLimiter,
            @Value("${springdoc.api-docs.enabled:false}") boolean swaggerEnabled)
            throws Exception {

        // 1. Reusable authorization policies

        var administrator = businessAccessPolicy.requireRoles(
                UserRole.ADMIN);

        var staff = businessAccessPolicy.requireRoles(
                UserRole.ADMIN,
                UserRole.OPERATIONS_MANAGER);

        var staffOrCustomer = businessAccessPolicy.requireRoles(
                UserRole.ADMIN,
                UserRole.OPERATIONS_MANAGER,
                UserRole.CUSTOMER);

        var staffOrDeliveryAgent = businessAccessPolicy.requireRoles(
                UserRole.ADMIN,
                UserRole.OPERATIONS_MANAGER,
                UserRole.DELIVERY_AGENT);

        var businessUser = businessAccessPolicy.requireRoles(
                UserRole.ADMIN,
                UserRole.OPERATIONS_MANAGER,
                UserRole.CUSTOMER,
                UserRole.DELIVERY_AGENT);

        http

            // 2. Stateless REST API configuration

            .csrf(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .requestCache(AbstractHttpConfigurer::disable)

            // 3. Session management

            .sessionManagement(session ->
                session.sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )

            // 4. JWT bearer authentication

            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt
                    .decoder(jwtDecoder)
                    .jwtAuthenticationConverter(jwtConverter)
                )
                .authenticationEntryPoint(securityErrorHandler)
                .accessDeniedHandler(securityErrorHandler)
            )

            // 5. Protect login before authentication and MVC deserialization

            .addFilterBefore(
                new LoginRateLimitFilter(
                    loginRateLimiter,
                    securityErrorHandler
                ),
                BearerTokenAuthenticationFilter.class
            )

            // 6. Explicit endpoint allowlist

            .authorizeHttpRequests(auth -> auth

                // SWAGGER DOCUMENTATION - ENABLED ONLY BY CONFIGURATION
                .requestMatchers(
                    HttpMethod.GET,
                    "/swagger-ui.html",
                    "/swagger-ui/**",
                    "/v3/api-docs",
                    "/v3/api-docs/**",
                    "/v3/api-docs.yaml"
                ).access((authentication, context) ->
                    new org.springframework.security.authorization.AuthorizationDecision(
                        swaggerEnabled
                    )
                )

                // PUBLIC ENDPOINTS
                .requestMatchers(
                    HttpMethod.GET,
                    "/actuator/health",
                    "/api/public/tracking/{trackingNo}"
                ).permitAll()
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/login"
                ).permitAll()

                // AUTHENTICATION MANAGEMENT
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/auth/me"
                ).authenticated()
                .requestMatchers(
                    HttpMethod.PATCH,
                    "/api/auth/change-password"
                ).authenticated()
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/logout"
                ).authenticated()

                // ADMINISTRATOR-ONLY ENDPOINTS
                .requestMatchers(
                    HttpMethod.GET,
                    "/actuator/info",
                    "/api/accounts",
                    "/api/accounts/{id}"
                ).access(administrator)
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/accounts"
                ).access(administrator)
                .requestMatchers(
                    HttpMethod.PATCH,
                    "/api/accounts/{id}/activate",
                    "/api/accounts/{id}/deactivate",
                    "/api/accounts/{id}/reset-password"
                ).access(administrator)

                // STAFF-ONLY READ OPERATIONS
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/customers",
                    "/api/customers/email/{email}",
                    "/api/customers/contact/{contact}",
                    "/api/customers/pagination/{pageNumber}/{pageSize}/{fieldName}",
                    "/api/delivery-agents",
                    "/api/delivery-agents/email/{email}",
                    "/api/delivery-agents/contact/{contact}",
                    "/api/delivery-agents/vehicle/{vehicleNumber}",
                    "/api/delivery-agents/rating/greater-than/{rating}",
                    "/api/delivery-agents/sort-by-rating",
                    "/api/warehouses",
                    "/api/warehouses/{id}",
                    "/api/warehouses/code/{warehouseCode}",
                    "/api/warehouses/city/{city}",
                    "/api/warehouses/status/{status}",
                    "/api/warehouses/active",
                    "/api/warehouses/available-capacity",
                    "/api/warehouses/pagination",
                    "/api/shipments",
                    "/api/shipments/warehouse/{warehouseId}",
                    "/api/shipments/route",
                    "/api/shipments/delivery-date",
                    "/api/shipments/status/{status}",
                    "/api/shipments/pagination",
                    "/api/packages",
                    "/api/packages/type/{packageType}",
                    "/api/packages/fragile/{fragile}",
                    "/api/payments",
                    "/api/payments/status/{paymentStatus}",
                    "/api/payments/page",
                    "/api/tracking-history",
                    "/api/tracking-history/page"
                ).access(staff)

                // STAFF OR CUSTOMER READ OPERATIONS
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/customers/{id}",
                    "/api/shipments/customer/{customerId}",
                    "/api/payments/{id}",
                    "/api/payments/shipment/{shipmentId}"
                ).access(staffOrCustomer)

                // STAFF OR DELIVERY AGENT READ OPERATIONS
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/delivery-agents/{id}",
                    "/api/shipments/agent/{agentId}"
                ).access(staffOrDeliveryAgent)

                // BUSINESS USER READ OPERATIONS
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/shipments/{id}",
                    "/api/shipments/tracking/{trackingNo}",
                    "/api/packages/{id}",
                    "/api/packages/shipment/{shipmentId}",
                    "/api/tracking-history/{id}",
                    "/api/tracking-history/shipment/{shipmentId}",
                    "/api/tracking-history/tracking-number/{trackingNo}"
                ).access(businessUser)
                
             // AI ASSISTANT - AUTHENTICATED BUSINESS USERS
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/ai/assistant"
                ).access(businessUser)

                // STAFF-ONLY CREATE OPERATIONS
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/customers",
                    "/api/delivery-agents",
                    "/api/warehouses",
                    "/api/shipments"
                ).access(staff)

                // STAFF-ONLY PUT OPERATIONS
                .requestMatchers(
                    HttpMethod.PUT,
                    "/api/customers/{id}",
                    "/api/delivery-agents/{id}",
                    "/api/warehouses/{id}"
                ).access(staff)

                // STAFF-ONLY PATCH OPERATIONS
                .requestMatchers(
                    HttpMethod.PATCH,
                    "/api/delivery-agents/{id}/rating",
                    "/api/warehouses/{id}",
                    "/api/warehouses/{id}/status",
                    "/api/warehouses/{id}/capacity",
                    "/api/shipments/{id}/agent",
                    "/api/shipments/{id}/warehouse",
                    "/api/shipments/{id}/destination",
                    "/api/shipments/{id}/details"
                ).access(staff)

                // STAFF OR CUSTOMER PATCH OPERATIONS
                .requestMatchers(
                    HttpMethod.PATCH,
                    "/api/customers/{id}",
                    "/api/shipments/{id}/cancel",
                    "/api/payments/{id}/process"
                ).access(staffOrCustomer)

                // STAFF OR DELIVERY AGENT PATCH OPERATIONS
                .requestMatchers(
                    HttpMethod.PATCH,
                    "/api/delivery-agents/{id}",
                    "/api/delivery-agents/{id}/availability",
                    "/api/shipments/{id}/status"
                ).access(staffOrDeliveryAgent)

                // STAFF-ONLY DELETE OPERATIONS
                .requestMatchers(
                    HttpMethod.DELETE,
                    "/api/customers/{id}",
                    "/api/delivery-agents/{id}",
                    "/api/warehouses/{id}",
                    "/api/shipments/{id}"
                ).access(staff)

                // Reject all unconfigured routes and methods

                .anyRequest().denyAll()
            )

            // 7. Security error handling

            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(securityErrorHandler)
                .accessDeniedHandler(securityErrorHandler)
            );

        return http.build();
    }
}
