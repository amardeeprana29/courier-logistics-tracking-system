package com.courier.logistics.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.courier.logistics.entity.Customer;

import jakarta.persistence.LockModeType;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long>  {
	
	// 1. create customer 
	boolean existsByEmail(String email);

    boolean existsByContact(String contact);
    
    // 2. get All Customer
    
	// 3. Get Customer By ID
	    Optional<Customer> findById(Long id);
	    
	// 4.  get by email
	    Optional<Customer> findByEmail(String email);
	    
	// 5. get by contact 
	    Optional<Customer> findByContact(String contact);
	  
	// 6. Get by  pagination and sorting 
	// 7. Update customer details 
	// 8. Delete Customer 
	    
	 // Fetch customer with database write lock

	    @Lock(LockModeType.PESSIMISTIC_WRITE)
	    @Query("SELECT c FROM Customer c WHERE c.id = :id")
	    Optional<Customer> findByIdForUpdate(@Param("id") Long id);
}
