package com.courier.logistics.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;

@Configuration
public class OpenApiConfig {

    public static final String SECURITY_SCHEME_NAME = "bearerAuth";

    private static final Map<String, String> TAG_NAMES = Map.ofEntries(
            Map.entry("account-management-controller", "Account Management"),
            Map.entry("authentication-controller", "Authentication"),
            Map.entry("customer-controller", "Customers"),
            Map.entry("delivery-agent-controller", "Delivery Agents"),
            Map.entry("logistics-ai-controller", "AI Assistant"),
            Map.entry("package-controller", "Packages"),
            Map.entry("payment-controller", "Payments"),
            Map.entry("public-tracking-controller", "Public Tracking"),
            Map.entry("shipment-controller", "Shipments"),
            Map.entry("tracking-history-controller", "Tracking History"),
            Map.entry("warehouse-controller", "Warehouses")
    );

    @Bean
    public OpenAPI courierOpenAPI() {

        return new OpenAPI()
                .info(new Info()
                        .title("Courier and Logistics Tracking System")
                        .version("1.0.0")
                        .description("""
                                Secure REST API for courier and logistics
                                management.

                                Features include shipment lifecycle management,
                                warehouse capacity management, delivery agent
                                allocation, payment processing, public tracking,
                                JWT authentication and AI-assisted logistics support.

                                Protected endpoints require JWT authentication,
                                appropriate roles and applicable ownership permissions.
                                """))
                .components(new Components()
                        .addSecuritySchemes(
                                SECURITY_SCHEME_NAME,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description("""
                                                Enter your JWT access token.
                                                Do not include the Bearer prefix.
                                                """)
                        ))
                .tags(new ArrayList<>(List.of(
                        new Tag()
                                .name("Authentication")
                                .description("Login, logout, password change and authenticated account information."),

                        new Tag()
                                .name("Account Management")
                                .description("Administrative user account management."),

                        new Tag()
                                .name("Customers")
                                .description("Customer registration, retrieval, updates and deactivation."),

                        new Tag()
                                .name("Delivery Agents")
                                .description("Delivery agent management, availability and ratings."),

                        new Tag()
                                .name("Warehouses")
                                .description("Warehouse operations, capacity and inventory management."),

                        new Tag()
                                .name("Shipments")
                                .description("Shipment creation, allocation, lifecycle and cancellation."),

                        new Tag()
                                .name("Packages")
                                .description("Package information and shipment package management."),

                        new Tag()
                                .name("Payments")
                                .description("Shipment payment information and payment processing."),

                        new Tag()
                                .name("Tracking History")
                                .description("Shipment tracking events and historical information."),

                        new Tag()
                                .name("Public Tracking")
                                .description("Public shipment tracking without authentication."),

                        new Tag()
                                .name("AI Assistant")
                                .description("Authenticated, read-only AI-assisted logistics support.")
                )));
    }

    @Bean
    public OpenApiCustomizer courierApiCustomizer() {

        return openApi -> {

            if (openApi.getPaths() == null) {
                return;
            }

            openApi.getPaths().forEach((path, pathItem) -> {

                pathItem.readOperationsMap().forEach((method, operation) -> {

                    // 1. Professional module names

                    if (operation.getTags() != null) {

                        operation.setTags(
                                operation.getTags()
                                        .stream()
                                        .map(tag -> TAG_NAMES.getOrDefault(tag, tag))
                                        .toList()
                        );
                    }

                    // 2. Public endpoint identification

                    boolean publicEndpoint =
                            (PathItem.HttpMethod.POST.equals(method)
                                    && "/api/auth/login".equals(path))
                            ||
                            (PathItem.HttpMethod.GET.equals(method)
                                    && "/api/public/tracking/{trackingNo}".equals(path));

                    // 3. JWT documentation requirements

                    if (publicEndpoint) {

                        operation.setSecurity(new ArrayList<>());

                    } else {

                        operation.setSecurity(List.of(
                                new SecurityRequirement()
                                        .addList(SECURITY_SCHEME_NAME)
                        ));

                        // 4. Common security responses

                        if (operation.getResponses() == null) {
                            operation.setResponses(new ApiResponses());
                        }

                        operation.getResponses().putIfAbsent(
                                "401",
                                new ApiResponse()
                                        .description("Authentication required or invalid access token.")
                        );

                        operation.getResponses().putIfAbsent(
                                "403",
                                new ApiResponse()
                                        .description("Insufficient permissions or access denied.")
                        );
                    }
                });
            });

            // 5. Remove old generated controller tags

            if (openApi.getTags() != null) {

                openApi.setTags(
                        openApi.getTags()
                                .stream()
                                .filter(tag -> !TAG_NAMES.containsKey(tag.getName()))
                                .toList()
                );
            }
        };
    }
}