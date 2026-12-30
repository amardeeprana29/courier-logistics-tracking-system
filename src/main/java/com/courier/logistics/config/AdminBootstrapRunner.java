package com.courier.logistics.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.courier.logistics.service.AdminBootstrapService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
@Profile("!test")
@ConditionalOnProperty(
        name = "courier.security.bootstrap.enabled",
        havingValue = "true",
        matchIfMissing = false)
public class AdminBootstrapRunner implements ApplicationRunner {

    private final AdminBootstrapService adminBootstrapService;

    @Value("${courier.security.bootstrap.email:}")
    private String email;

    @Value("${courier.security.bootstrap.password:}")
    private String password;


    @Override
    public void run(ApplicationArguments args) {

        boolean created =
                adminBootstrapService.bootstrapAdministrator(
                        email,
                        password);

        if (created) {

            log.info(
                    "Initial administrator account created successfully");

        } else {

            log.info(
                    "Administrator bootstrap skipped: active administrator exists");
        }
    }
}