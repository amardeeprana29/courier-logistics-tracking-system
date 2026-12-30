package com.courier.logistics.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.courier.logistics.security.CustomUserDetailsService;

@Configuration
public class AuthenticationConfig {

    // 1. Database Authentication Provider

    @Bean
    public DaoAuthenticationProvider authenticationProvider(
            CustomUserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder) {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(
                        userDetailsService);

        provider.setPasswordEncoder(passwordEncoder);

        provider.setHideUserNotFoundExceptions(true);

        return provider;
    }


    // 2. Authentication Manager

    @Bean
    public AuthenticationManager authenticationManager(
            DaoAuthenticationProvider authenticationProvider) {

        ProviderManager authenticationManager =
                new ProviderManager(authenticationProvider);

        authenticationManager
                .setEraseCredentialsAfterAuthentication(true);

        return authenticationManager;
    }
}