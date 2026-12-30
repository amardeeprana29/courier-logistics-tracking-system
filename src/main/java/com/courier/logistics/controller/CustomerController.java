
package com.courier.logistics.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.courier.logistics.dto.CustomerRequest;
import com.courier.logistics.dto.CustomerResponse;
import com.courier.logistics.dto.CustomerUpdateRequest;
import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.service.CustomerService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import com.courier.logistics.security.AccountPrincipal;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/customers")
@PreAuthorize("@businessAccessPolicy.isStaff(authentication)")
public class CustomerController {

    @Autowired
    private CustomerService customerService;

    // 1. Create Customer
    @PostMapping
    public ResponseEntity<ResponseStructure<CustomerResponse>> createCustomer(
            @Valid @RequestBody CustomerRequest request) {

        ResponseStructure<CustomerResponse> response =
                customerService.createCustomer(request);

        return new ResponseEntity<>(
                response,
                HttpStatus.CREATED
        );
    }
    
	 // 2. Get All Customers
	    @GetMapping
	    public ResponseEntity<ResponseStructure<List<CustomerResponse>>> getAllCustomers() {
	
	        ResponseStructure<List<CustomerResponse>> response =
	                customerService.getAllCustomers();
	
	        return new ResponseEntity<>(response, HttpStatus.OK);
	    }
	    
	 // 3. Get Customer By ID

	    @GetMapping("/{id}")
	    @PreAuthorize("@businessAccessPolicy.isStaffOrCustomer(authentication)")
	    public ResponseEntity<ResponseStructure<CustomerResponse>>
	            getCustomerById(
	                    @PathVariable Long id,
	                    @AuthenticationPrincipal
	                    AccountPrincipal principal) {

	        ResponseStructure<CustomerResponse> response =
	                customerService.getAuthorizedCustomerById(
	                        id, principal);

	        return new ResponseEntity<>(
	                response, HttpStatus.OK);
	    }
	    
	 // 4. Get Customer By Email
	    @GetMapping("/email/{email}")
	    public ResponseEntity<ResponseStructure<CustomerResponse>> getCustomerByEmail(
	            @PathVariable String email) {

	        ResponseStructure<CustomerResponse> response =
	                customerService.getCustomerByEmail(email);

	        return new ResponseEntity<>(response, HttpStatus.OK);
	    }
	    
	 // 5. Get Customer By Contact
	    @GetMapping("/contact/{contact}")
	    public ResponseEntity<ResponseStructure<CustomerResponse>> getCustomerByContact(
	            @PathVariable String contact) {

	        ResponseStructure<CustomerResponse> response =
	                customerService.getCustomerByContact(contact);

	        return new ResponseEntity<>(response, HttpStatus.OK);
	    }
	    
	 // 6. Get Customers By Pagination and Sorting
	    @GetMapping("/pagination/{pageNumber}/{pageSize}/{fieldName}")
	    public ResponseEntity<ResponseStructure<Page<CustomerResponse>>> getCustomersByPaginationAndSorting(
	            @PathVariable int pageNumber,
	            @PathVariable int pageSize,
	            @PathVariable String fieldName) {

	        ResponseStructure<Page<CustomerResponse>> response =
	                customerService.getCustomersByPaginationAndSorting(
	                        pageNumber, pageSize, fieldName);

	        return new ResponseEntity<>(response, HttpStatus.OK);
	    }
	    

	 // 7. Update Customer Details - PATCH

	    @PatchMapping("/{id}")
	    @PreAuthorize("@businessAccessPolicy.isStaffOrCustomer(authentication)")
	    public ResponseEntity<ResponseStructure<CustomerResponse>>
	            updateCustomer(
	                    @PathVariable Long id,
	                    @RequestBody CustomerUpdateRequest request,
	                    @AuthenticationPrincipal
	                    AccountPrincipal principal) {

	        ResponseStructure<CustomerResponse> response =
	                customerService.updateAuthorizedCustomer(
	                        id, request, principal);

	        return new ResponseEntity<>(
	                response, HttpStatus.OK);
	    }
	    
	 // 8. Update Customer Details - PUT
	    @PutMapping("/{id}")
	    public ResponseEntity<ResponseStructure<CustomerResponse>> replaceCustomer(
	            @PathVariable Long id,
	            @Valid @RequestBody CustomerRequest request) {

	        ResponseStructure<CustomerResponse> response =
	                customerService.replaceCustomer(id, request);

	        return new ResponseEntity<>(response, HttpStatus.OK);
	    }
	    
	 // 9. Delete Customer - Soft Delete
	    @DeleteMapping("/{id}")
	    public ResponseEntity<ResponseStructure<String>> deleteCustomer(
	            @PathVariable Long id) {

	        ResponseStructure<String> response =
	                customerService.deleteCustomer(id);

	        return new ResponseEntity<>(response, HttpStatus.OK);
	    }
}
