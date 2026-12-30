package com.courier.logistics.security;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.courier.logistics.enums.UserRole;

import lombok.Getter;

public class AccountPrincipal
        implements UserDetails, CredentialsContainer {

    private static final long serialVersionUID = 1L;


    // 1. Account Information

    @Getter
    private final Long accountId;

    private final String email;

    private String passwordHash;

    @Getter
    private final UserRole role;


    // 2. Account Status

    @Getter
    private final boolean active;

    @Getter
    private final boolean passwordChangeRequired;

    @Getter
    private final long tokenVersion;


    // 3. Linked Business Profiles

    @Getter
    private final Long customerId;

    @Getter
    private final Long deliveryAgentId;


    // 4. Constructor

    public AccountPrincipal(
            Long accountId,
            String email,
            String passwordHash,
            UserRole role,
            boolean active,
            boolean passwordChangeRequired,
            long tokenVersion,
            Long customerId,
            Long deliveryAgentId) {

        this.accountId = accountId;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.active = active;
        this.passwordChangeRequired =
                passwordChangeRequired;
        this.tokenVersion = tokenVersion;
        this.customerId = customerId;
        this.deliveryAgentId = deliveryAgentId;
    }


    // 5. Role-Based Authorities

    @Override
    public Collection<? extends GrantedAuthority>
            getAuthorities() {

        return List.of(
                new SimpleGrantedAuthority(
                        "ROLE_" + role.name()));
    }


    // 6. Authentication Credentials

    @Override
    public String getUsername() {

        return email;
    }

    @Override
    public String getPassword() {

        return passwordHash;
    }


    // 7. Account State

    @Override
    public boolean isAccountNonExpired() {

        return true;
    }

    @Override
    public boolean isAccountNonLocked() {

        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {

        return true;
    }

    @Override
    public boolean isEnabled() {

        return active;
    }


    // 8. Erase Credentials After Authentication

    @Override
    public void eraseCredentials() {

        this.passwordHash = null;
    }
}