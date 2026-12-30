
package com.courier.logistics.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.courier.logistics.entity.Warehouse;
import com.courier.logistics.enums.WarehouseStatus;

import jakarta.persistence.LockModeType;

@Repository
public interface WarehouseRepository extends JpaRepository<Warehouse, Long> {

    // Find warehouse by unique fields
    Optional<Warehouse> findByWarehouseCode(String warehouseCode);

    Optional<Warehouse> findByEmail(String email);

    Optional<Warehouse> findByContact(String contact);

    // Find warehouses by location
    List<Warehouse> findByCityIgnoreCase(String city);

    List<Warehouse> findByStateIgnoreCase(String state);

    // Find warehouses by operational status
    List<Warehouse> findByOperationalStatus(WarehouseStatus operationalStatus);

    // Find all active warehouses
    List<Warehouse> findByActiveTrue();

    // Check duplicate records
    boolean existsByWarehouseCode(String warehouseCode);

    boolean existsByEmail(String email);

    boolean existsByContact(String contact);

    // Find warehouses having sufficient remaining package and weight capacity
    @Query("""
            SELECT w FROM Warehouse w
            WHERE w.active = true
            AND w.operationalStatus = :status
            AND (w.capacity - w.currentOccupancy) >= :requiredPackages
            AND (w.capacityWeight - w.currentWeight) >= :requiredWeight
            """)
    List<Warehouse> findWarehousesWithAvailableCapacity(
            @Param("status") WarehouseStatus status,
            @Param("requiredPackages") Integer requiredPackages,
            @Param("requiredWeight") BigDecimal requiredWeight);
    
	 // Duplicate validation during warehouse updates
	
	    boolean existsByWarehouseCodeAndIdNot(
	            String warehouseCode, Long id);
	
	    boolean existsByEmailAndIdNot(
	            String email, Long id);
	
	    boolean existsByContactAndIdNot(
	            String contact, Long id);
	    
	 // Fetch warehouse with database write lock

	    @Lock(LockModeType.PESSIMISTIC_WRITE)
	    @Query("SELECT w FROM Warehouse w WHERE w.id = :id")
	    Optional<Warehouse> findByIdForUpdate(@Param("id") Long id);
    
}
