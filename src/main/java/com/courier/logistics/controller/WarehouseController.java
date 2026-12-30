
package com.courier.logistics.controller;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.dto.WarehouseCapacityUpdateRequest;
import com.courier.logistics.dto.WarehousePatchRequest;
import com.courier.logistics.dto.WarehouseRequest;
import com.courier.logistics.dto.WarehouseResponse;
import com.courier.logistics.dto.WarehouseStatusUpdateRequest;
import com.courier.logistics.service.WarehouseService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/warehouses")
@RequiredArgsConstructor
@Validated
@PreAuthorize("@businessAccessPolicy.isStaff(authentication)")
public class WarehouseController {

    private final WarehouseService warehouseService;

    // 1. Create Warehouse 
    @PostMapping
    public ResponseEntity<ResponseStructure<WarehouseResponse>> createWarehouse(
            @Valid @RequestBody WarehouseRequest request) {

        ResponseStructure<WarehouseResponse> response =
                warehouseService.createWarehouse(request);

        return new ResponseEntity<>(
                response,
                HttpStatus.CREATED
        );
    }
    
    // 2. Get All Warehouse 
    @GetMapping
    public ResponseEntity<ResponseStructure<List<WarehouseResponse>>> getAllWarehouses() {

        ResponseStructure<List<WarehouseResponse>> response =
                warehouseService.getAllWarehouses();

        return new ResponseEntity<>(response, HttpStatus.OK);
    }
    
    // 3. Get Warehouse By Id
	@GetMapping("/{id}")
	public ResponseEntity<ResponseStructure<WarehouseResponse>> getWarehouseById(
	        @PathVariable Long id) {
	
	    ResponseStructure<WarehouseResponse> response =
	            warehouseService.getWarehouseById(id);
	
	    return new ResponseEntity<>(response, HttpStatus.OK);
	}
	

	// 4. Get Warehouse By Code
	@GetMapping("/code/{warehouseCode}")
	public ResponseEntity<ResponseStructure<WarehouseResponse>> getWarehouseByCode(
	        @PathVariable String warehouseCode) {

	    ResponseStructure<WarehouseResponse> response =
	            warehouseService.getWarehouseByCode(warehouseCode);

	    return new ResponseEntity<>(response, HttpStatus.OK);
	}

	// 5. Get Warehouses By City
	@GetMapping("/city/{city}")
	public ResponseEntity<ResponseStructure<List<WarehouseResponse>>> getWarehousesByCity(
	        @PathVariable String city) {

	    ResponseStructure<List<WarehouseResponse>> response =
	            warehouseService.getWarehousesByCity(city);

	    return new ResponseEntity<>(response, HttpStatus.OK);
	}


	// 6. Get Warehouses By Operational Status
	@GetMapping("/status/{status}")
	public ResponseEntity<ResponseStructure<List<WarehouseResponse>>> getWarehousesByOperationalStatus(
	        @PathVariable String status) {

	    ResponseStructure<List<WarehouseResponse>> response =
	            warehouseService.getWarehousesByOperationalStatus(status);

	    return new ResponseEntity<>(response, HttpStatus.OK);
	}


	// 7. Get Active Warehouses
	@GetMapping("/active")
	public ResponseEntity<ResponseStructure<List<WarehouseResponse>>> getActiveWarehouses() {

	    ResponseStructure<List<WarehouseResponse>> response =
	            warehouseService.getActiveWarehouses();

	    return new ResponseEntity<>(response, HttpStatus.OK);
	}
	

	// 8. Get Warehouses By Available Capacity
	@GetMapping("/available-capacity")
	public ResponseEntity<ResponseStructure<List<WarehouseResponse>>> getWarehousesByAvailableCapacity(
	        @RequestParam Integer requiredPackages,
	        @RequestParam BigDecimal requiredWeight) {

	    ResponseStructure<List<WarehouseResponse>> response =
	            warehouseService.getWarehousesByAvailableCapacity(
	                    requiredPackages, requiredWeight);

	    return new ResponseEntity<>(response, HttpStatus.OK);
	}

	// 9. Pagination and Sorting
	@GetMapping("/pagination")
	public ResponseEntity<ResponseStructure<Page<WarehouseResponse>>> getWarehousesWithPaginationAndSorting(
	        @RequestParam(defaultValue = "0") int page,
	        @RequestParam(defaultValue = "5") int size,
	        @RequestParam(defaultValue = "id") String sortBy,
	        @RequestParam(defaultValue = "ASC") String sortDirection) {

	    ResponseStructure<Page<WarehouseResponse>> response =
	            warehouseService.getWarehousesWithPaginationAndSorting(
	                    page, size, sortBy, sortDirection);

	    return new ResponseEntity<>(response, HttpStatus.OK);
	}


	// 10. PUT Update Warehouse
	@PutMapping("/{id}")
	public ResponseEntity<ResponseStructure<WarehouseResponse>> replaceWarehouse(
	        @PathVariable Long id,
	        @Valid @RequestBody WarehouseRequest request) {

	    ResponseStructure<WarehouseResponse> response =
	            warehouseService.replaceWarehouse(id, request);

	    return new ResponseEntity<>(response, HttpStatus.OK);
	}
	

	// 11. PATCH Update Warehouse
	@PatchMapping("/{id}")
	public ResponseEntity<ResponseStructure<WarehouseResponse>> updateWarehouse(
	        @PathVariable Long id,
	        @Valid @RequestBody WarehousePatchRequest request) {

	    ResponseStructure<WarehouseResponse> response =
	            warehouseService.updateWarehouse(id, request);

	    return new ResponseEntity<>(response, HttpStatus.OK);
	}


	// 12. Update Warehouse Operational Status
	@PatchMapping("/{id}/status")
	public ResponseEntity<ResponseStructure<WarehouseResponse>> updateWarehouseOperationalStatus(
	        @PathVariable Long id,
	        @Valid @RequestBody WarehouseStatusUpdateRequest request) {

	    ResponseStructure<WarehouseResponse> response =
	            warehouseService.updateWarehouseOperationalStatus(id, request);

	    return new ResponseEntity<>(response, HttpStatus.OK);
	}
	

	// 13. Update Warehouse Capacity
	@PatchMapping("/{id}/capacity")
	public ResponseEntity<ResponseStructure<WarehouseResponse>> updateWarehouseCapacity(
	        @PathVariable Long id,
	        @Valid @RequestBody WarehouseCapacityUpdateRequest request) {

	    ResponseStructure<WarehouseResponse> response =
	            warehouseService.updateWarehouseCapacity(id, request);

	    return new ResponseEntity<>(response, HttpStatus.OK);
	}


	// 14. Soft Delete Warehouse
	@DeleteMapping("/{id}")
	public ResponseEntity<ResponseStructure<WarehouseResponse>> deleteWarehouse(
	        @PathVariable Long id) {

	    ResponseStructure<WarehouseResponse> response =
	            warehouseService.deleteWarehouse(id);

	    return new ResponseEntity<>(response, HttpStatus.OK);
	}

}
