
package com.courier.logistics.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.courier.logistics.entity.DeliveryAgent;

import jakarta.persistence.LockModeType;

@Repository
public interface DeliveryAgentRepository extends JpaRepository<DeliveryAgent, Long> {

	// 1. Create Agent
	// 2. Get All Agent
	// 3. Get Agent By Id
	Optional<DeliveryAgent> findById(Long id);
	// Get By Email 
	Optional<DeliveryAgent> findByEmail(String email);
	// 4. Get By Vehicle Number 
		boolean existsByVehicleNumber(String vehicleNumber);
		Optional<DeliveryAgent> findByVehicleNumber(String vehicleNumber);
		// 5. Get By Contact
		boolean existsByContact(String contact);
		Optional<DeliveryAgent> findByContact(String contact);
	// 6. Update Agent
		boolean existsByEmailAndIdNot(String email, Long id);

		boolean existsByContactAndIdNot(String contact, Long id);

		boolean existsByVehicleNumberAndIdNot(String vehicleNumber, Long id);

		boolean existsByLicenseNumberAndIdNot(String licenseNumber, Long id);
	// 7. Delete Agent
	// 8. Update Availibility
		
	// 9. Get By Rating Gretaer Than A Value
		List<DeliveryAgent> findByRatingGreaterThan(Double rating);
	// 10. Sort By Rating
    
		boolean existsByEmail(String email);

		boolean existsByLicenseNumber(String licenseNumber);

		// Fetch delivery agent with database write lock

		@Lock(LockModeType.PESSIMISTIC_WRITE)
		@Query("SELECT d FROM DeliveryAgent d WHERE d.id = :id")
		Optional<DeliveryAgent> findByIdForUpdate(@Param("id") Long id);
}
