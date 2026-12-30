
package com.courier.logistics.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.courier.logistics.enums.UserRole;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(
    name = "user_accounts",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_user_account_email",
            columnNames = "email"
        ),
        @UniqueConstraint(
            name = "uk_user_account_customer",
            columnNames = "customer_id"
        ),
        @UniqueConstraint(
            name = "uk_user_account_agent",
            columnNames = "delivery_agent_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class UserAccount {

    // 1. Account Identification

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // 2. Authentication Credentials

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String email;

    @NotBlank
    @Column(
        name = "password_hash",
        nullable = false,
        length = 255
    )
    private String passwordHash;


    // 3. Role-Based Authorization

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private UserRole role;


    // 4. Account Status

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private boolean passwordChangeRequired = true;


    // 5. JWT Revocation

    @PositiveOrZero
    @Column(nullable = false)
    private long tokenVersion = 0L;


    // 6. Optimistic Locking

    @Version
    private Long version;


    // 7. Customer Association

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")
    private Customer customer;


    // 8. Delivery Agent Association

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_agent_id")
    private DeliveryAgent deliveryAgent;


    // 9. Automatic Timestamps

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;


    // 10. Account Relationship Validation

    @AssertTrue(
        message = "Account role and profile association are invalid"
    )
    @Transient
    public boolean isRoleAssociationValid() {

        if (role == null) {
            return false;
        }

        return switch (role) {

            case ADMIN, OPERATIONS_MANAGER ->
                customer == null && deliveryAgent == null;

            case CUSTOMER ->
                customer != null && deliveryAgent == null;

            case DELIVERY_AGENT ->
                customer == null && deliveryAgent != null;
        };
    }
}
