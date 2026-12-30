package com.courier.logistics.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.courier.logistics.entity.UserAccount;
import com.courier.logistics.enums.UserRole;

import jakarta.persistence.LockModeType;

@Repository
public interface UserAccountRepository
        extends JpaRepository<UserAccount, Long> {

    // 1. Find Account by Login Email

    Optional<UserAccount> findByEmailIgnoreCase(
            String email);


    // 2. Check Login Email Uniqueness

    boolean existsByEmailIgnoreCase(
            String email);


    // 3. Check Customer Account Association

    boolean existsByCustomer_Id(
            Long customerId);


    // 4. Check Delivery Agent Account Association

    boolean existsByDeliveryAgent_Id(
            Long deliveryAgentId);


    // 5. Count Active Accounts by Role

    long countByRoleAndActiveTrue(
            UserRole role);


    // 6. Fetch Account with Authentication Profile

    @EntityGraph(attributePaths = {
        "customer",
        "deliveryAgent"
    })
    Optional<UserAccount> findWithProfilesByEmailIgnoreCase(
            String email);


    // 7. Fetch and Lock Account for Lifecycle Operations

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM UserAccount u WHERE u.id = :id")
    Optional<UserAccount> findByIdForUpdate(
            @Param("id") Long id);
	    
	 // 8. Fetch Account by ID with Authentication Profiles
	
	    @EntityGraph(attributePaths = {
	        "customer",
	        "deliveryAgent"
	    })
	    Optional<UserAccount> findWithProfilesById(Long id);
	    
	 // 9. Lock Account Associated with Customer
	
	    @Lock(LockModeType.PESSIMISTIC_WRITE)
	    @Query("SELECT u FROM UserAccount u WHERE u.customer.id = :customerId")
	    Optional<UserAccount> findByCustomerIdForUpdate(
	            @Param("customerId") Long customerId);


    // 10. Lock Account Associated with Delivery Agent

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM UserAccount u WHERE u.deliveryAgent.id = :agentId")
    Optional<UserAccount> findByDeliveryAgentIdForUpdate(
            @Param("agentId") Long agentId);

}