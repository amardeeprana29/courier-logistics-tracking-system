package com.courier.logistics.service;


import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.courier.logistics.dto.CustomerRequest;
import com.courier.logistics.dto.CustomerResponse;
import com.courier.logistics.dto.CustomerUpdateRequest;
import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.entity.Customer;
import com.courier.logistics.enums.ShipmentStatus;
import com.courier.logistics.exception.ContactAlreadyExistsException;
import com.courier.logistics.exception.CustomerAlreadyInactiveException;
import com.courier.logistics.exception.CustomerConflictException;
import com.courier.logistics.exception.EmailAlreadyExistsException;
import com.courier.logistics.exception.IdNotFoundException;
import com.courier.logistics.exception.NoCustomerFoundException;
import com.courier.logistics.repository.CustomerRepository;
import com.courier.logistics.repository.ShipmentRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

import com.courier.logistics.dto.CustomerSelfUpdateRequest;
import com.courier.logistics.exception.InvalidAccountRequestException;

import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.security.BusinessProfileSecurityService;
import com.courier.logistics.security.BusinessProfileSecurityService.AccessMode;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CustomerService {
	
	
	private final CustomerRepository customerRepository;
	private final ShipmentRepository shipmentRepository;
	private final BusinessProfileSecurityService businessProfileSecurityService;
	
	 private static final Set<ShipmentStatus> TERMINAL_STATUSES =
	            Set.of(
	                    ShipmentStatus.DELIVERED,
	                    ShipmentStatus.CANCELLED,
	                    ShipmentStatus.RETURNED
	            );
	 
	// 1. create customer 
	public ResponseStructure<CustomerResponse> createCustomer(CustomerRequest request) {

	    if (customerRepository.existsByEmail(request.getEmail())) {
	        throw new EmailAlreadyExistsException("Email already exists");
	    }

	    if (customerRepository.existsByContact(request.getContact())) {
	        throw new ContactAlreadyExistsException("Contact already exists");
	    }

	    Customer customer = new Customer();
	    customer.setName(request.getName());
	    customer.setEmail(request.getEmail());
	    customer.setContact(request.getContact());
	    customer.setAddress(request.getAddress());

	    Customer savedCustomer = customerRepository.save(customer);

	    CustomerResponse response = new CustomerResponse();
	    response.setId(savedCustomer.getId());
	    response.setName(savedCustomer.getName());
	    response.setEmail(savedCustomer.getEmail());
	    response.setContact(savedCustomer.getContact());
	    response.setAddress(savedCustomer.getAddress());

	    ResponseStructure<CustomerResponse> res = new ResponseStructure<>();
	    res.setStatusCode(HttpStatus.CREATED.value());
	    res.setMessage("Customer created successfully");
	    res.setData(response);

	    return res;
	}
	
	
	// 2. get All Customer
	public ResponseStructure<List<CustomerResponse>> getAllCustomers()
	{
		List<Customer> customers = customerRepository.findAll();
		
		if (customers.isEmpty()) {
		    throw new NoCustomerFoundException("No customer records found");
		}
		// convert customer to customer response 
		 List<CustomerResponse> responses = customers.stream()
		            .map(customer -> {
		                CustomerResponse response = new CustomerResponse();
		                response.setId(customer.getId());
		                response.setName(customer.getName());
		                response.setEmail(customer.getEmail());
		                response.setContact(customer.getContact());
		                response.setAddress(customer.getAddress());
		                return response;
		            })
		            .toList();
		
		 ResponseStructure<List<CustomerResponse>> res = new ResponseStructure<>();
		    res.setStatusCode(HttpStatus.OK.value());
		    res.setMessage("Customers fetched successfully");
		    res.setData(responses);

		    return res;
	}
	
	// 3. Get Customer By ID
	public ResponseStructure<CustomerResponse> getCustomerById(Long id) {

	    Customer customer = customerRepository.findById(id)
	            .orElseThrow(() ->
	                    new IdNotFoundException("Customer not found with id: " + id));

	    CustomerResponse response = new CustomerResponse();
	    response.setId(customer.getId());
	    response.setName(customer.getName());
	    response.setEmail(customer.getEmail());
	    response.setContact(customer.getContact());
	    response.setAddress(customer.getAddress());

	    ResponseStructure<CustomerResponse> res = new ResponseStructure<>();
	    res.setStatusCode(HttpStatus.OK.value());
	    res.setMessage("Customer fetched successfully");
	    res.setData(response);

	    return res;
	}
	
	// 4. Get Customer By Email
	public ResponseStructure<CustomerResponse> getCustomerByEmail(String email) {

	    Customer customer = customerRepository.findByEmail(email)
	            .orElseThrow(() ->
	                    new NoCustomerFoundException(
	                            "Customer not found with email: " + email));

	    CustomerResponse response = new CustomerResponse();
	    response.setId(customer.getId());
	    response.setName(customer.getName());
	    response.setEmail(customer.getEmail());
	    response.setContact(customer.getContact());
	    response.setAddress(customer.getAddress());

	    ResponseStructure<CustomerResponse> res = new ResponseStructure<>();
	    res.setStatusCode(HttpStatus.OK.value());
	    res.setMessage("Customer fetched successfully");
	    res.setData(response);

	    return res;
	}
	
	// 5. Get Customer By Contact
	public ResponseStructure<CustomerResponse> getCustomerByContact(String contact) {

	    Customer customer = customerRepository.findByContact(contact)
	            .orElseThrow(() ->
	                    new NoCustomerFoundException(
	                            "Customer not found with contact: " + contact));

	    CustomerResponse response = new CustomerResponse();
	    response.setId(customer.getId());
	    response.setName(customer.getName());
	    response.setEmail(customer.getEmail());
	    response.setContact(customer.getContact());
	    response.setAddress(customer.getAddress());

	    ResponseStructure<CustomerResponse> res = new ResponseStructure<>();
	    res.setStatusCode(HttpStatus.OK.value());
	    res.setMessage("Customer fetched successfully");
	    res.setData(response);

	    return res;
	}
	
	// 6. Get Customers By Pagination and Sorting
	public ResponseStructure<Page<CustomerResponse>> getCustomersByPaginationAndSorting(
	        int pageNumber, int pageSize, String fieldName) {

	    Page<Customer> page = customerRepository.findAll(
	            PageRequest.of(
	                    pageNumber,
	                    pageSize,
	                    Sort.by(fieldName).ascending()
	            )
	    );

	    if (page.isEmpty()) {
	        throw new NoCustomerFoundException("Page is Empty");
	    }

	    Page<CustomerResponse> customerPage = page.map(customer -> {
	        CustomerResponse response = new CustomerResponse();
	        response.setId(customer.getId());
	        response.setName(customer.getName());
	        response.setEmail(customer.getEmail());
	        response.setContact(customer.getContact());
	        response.setAddress(customer.getAddress());
	        return response;
	    });

	    ResponseStructure<Page<CustomerResponse>> res =
	            new ResponseStructure<>();

	    res.setStatusCode(HttpStatus.OK.value());
	    res.setMessage("Data sorted based on " + fieldName);
	    res.setData(customerPage);

	    return res;
	}
	
	
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ResponseStructure<CustomerResponse> updateCustomer(
	        Long id, CustomerUpdateRequest request) {

	    Customer customer = customerRepository.findByIdForUpdate(id)
	            .orElseThrow(() ->
	                    new IdNotFoundException(
	                            "Customer not found with id: " + id));

	    if (request.getName() != null)
	        customer.setName(request.getName());

	    if (request.getEmail() != null) {
	        if (!customer.getEmail().equals(request.getEmail())
	                && customerRepository.existsByEmail(request.getEmail())) {
	            throw new EmailAlreadyExistsException(
	                    "Email already exists: " + request.getEmail());
	        }
	        customer.setEmail(request.getEmail());
	    }

	    if (request.getContact() != null) {
	        if (!customer.getContact().equals(request.getContact())
	                && customerRepository.existsByContact(request.getContact())) {
	            throw new ContactAlreadyExistsException(
	                    "Contact already exists: " + request.getContact());
	        }
	        customer.setContact(request.getContact());
	    }

	    if (request.getAddress() != null)
	        customer.setAddress(request.getAddress());

	    Customer updatedCustomer = customerRepository.save(customer);

	    CustomerResponse response = new CustomerResponse();
	    response.setId(updatedCustomer.getId());
	    response.setName(updatedCustomer.getName());
	    response.setEmail(updatedCustomer.getEmail());
	    response.setContact(updatedCustomer.getContact());
	    response.setAddress(updatedCustomer.getAddress());

	    ResponseStructure<CustomerResponse> res = new ResponseStructure<>();
	    res.setStatusCode(HttpStatus.OK.value());
	    res.setMessage("Customer updated successfully");
	    res.setData(response);

	    return res;
	}
	
	
	// 8. Update Customer Details - PUT

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ResponseStructure<CustomerResponse> replaceCustomer(
	        Long id, CustomerRequest request) {

	    Customer customer = customerRepository.findByIdForUpdate(id)
	            .orElseThrow(() ->
	                    new IdNotFoundException(
	                            "Customer not found with id: " + id));

	    if (!customer.getEmail().equals(request.getEmail())
	            && customerRepository.existsByEmail(request.getEmail())) {
	        throw new EmailAlreadyExistsException(
	                "Email already exists: " + request.getEmail());
	    }

	    if (!customer.getContact().equals(request.getContact())
	            && customerRepository.existsByContact(request.getContact())) {
	        throw new ContactAlreadyExistsException(
	                "Contact already exists: " + request.getContact());
	    }

	    customer.setName(request.getName());
	    customer.setEmail(request.getEmail());
	    customer.setContact(request.getContact());
	    customer.setAddress(request.getAddress());

	    Customer updatedCustomer = customerRepository.save(customer);

	    CustomerResponse response = new CustomerResponse();
	    response.setId(updatedCustomer.getId());
	    response.setName(updatedCustomer.getName());
	    response.setEmail(updatedCustomer.getEmail());
	    response.setContact(updatedCustomer.getContact());
	    response.setAddress(updatedCustomer.getAddress());

	    ResponseStructure<CustomerResponse> res =
	            new ResponseStructure<>();

	    res.setStatusCode(HttpStatus.OK.value());
	    res.setMessage("Customer details replaced successfully");
	    res.setData(response);

	    return res;
	}
	
	// 9. Delete Customer - Soft Delete

	// Helper - Validate Customer Deactivation

	private void validateCustomerDeactivation(Long customerId) {

	    boolean hasOngoingShipments = shipmentRepository
	            .existsByCustomer_IdAndStatusNotIn(
	                    customerId,
	                    TERMINAL_STATUSES);

	    if (hasOngoingShipments) {

	        throw new CustomerConflictException(
	                "Customer cannot be deactivated because "
	                + "ongoing shipments are associated with this customer");
	    }
	}
	
	// 9. Delete Customer - Soft Delete with Account Revocation

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ResponseStructure<String> deleteCustomer(Long id) {

	    // 1. Acquire account lifecycle lock.

	    businessProfileSecurityService
	            .lockAccountManagement();

	    // 2. Fetch and lock customer.

	    Customer customer = customerRepository
	            .findByIdForUpdate(id)
	            .orElseThrow(() ->
	                    new IdNotFoundException(
	                            "Customer not found with id: " + id));

	    // 3. Check whether customer is already inactive.

	    if (!customer.isActive()) {

	        throw new CustomerAlreadyInactiveException(
	                "Customer is already inactive with id: " + id);
	    }

	    // 4. Preserve ongoing shipment validation.

	    validateCustomerDeactivation(id);

	    // 5. Perform soft deletion.

	    customer.setActive(false);

	    customerRepository.saveAndFlush(customer);

	    // 6. Revoke linked authentication account.

	    businessProfileSecurityService
	            .revokeCustomerAccount(id);

	    // 7. Prepare response.

	    ResponseStructure<String> res =
	            new ResponseStructure<>();

	    res.setStatusCode(HttpStatus.OK.value());

	    res.setMessage(
	            "Customer deactivated successfully");

	    res.setData("Customer ID: " + id);

	    return res;
	}
	
	// =====================================================
	// SECURED CUSTOMER PROFILE OPERATIONS
	// =====================================================

	// 1. Authorized Customer Retrieval

	@Transactional(readOnly = true)
	public ResponseStructure<CustomerResponse>
	        getAuthorizedCustomerById(
	                Long id,
	                AccountPrincipal principal) {

	    AccessMode mode =
	            businessProfileSecurityService
	                    .authorizeCustomer(id, principal);

	    if (mode == AccessMode.STAFF) {

	        return getCustomerById(id);
	    }

	    Customer customer = customerRepository.findById(id)
	            .orElseThrow(() ->
	                    new IdNotFoundException(
	                            "Customer not found"));

	    if (!customer.isActive()) {

	        throw new BadCredentialsException(
	                "Authentication failed");
	    }

	    return buildCustomerProfileResponse(
	            customer,
	            "Customer fetched successfully");
	}


	// 2. Authorized Customer Profile Update

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public ResponseStructure<CustomerResponse>
	        updateAuthorizedCustomer(
	                Long id,
	                CustomerUpdateRequest request,
	                AccountPrincipal principal) {

	    AccessMode mode =
	            businessProfileSecurityService
	                    .authorizeCustomer(id, principal);

	    if (request == null) {

	        throw new InvalidAccountRequestException(
	                "Customer update request is required");
	    }

	    // Staff retain existing administrative permissions.

	    if (mode == AccessMode.STAFF) {

	        return updateCustomer(id, request);
	    }

	    // Customers cannot change email addresses.

	    if (request.getEmail() != null) {

	        throw new AccessDeniedException("Access denied");
	    }

	    CustomerSelfUpdateRequest selfRequest =
	            new CustomerSelfUpdateRequest(
	                    request.getName(),
	                    request.getContact(),
	                    request.getAddress());

	    return updateOwnCustomer(id, selfRequest, principal);
	}


	// 3. Restricted Self-Service Mutation

	private ResponseStructure<CustomerResponse>
	        updateOwnCustomer(
	                Long id,
	                CustomerSelfUpdateRequest request,
	                AccountPrincipal principal) {

	    if (request.name() == null
	            && request.contact() == null
	            && request.address() == null) {

	        throw new InvalidAccountRequestException(
	                "At least one allowed field must be provided");
	    }

	    businessProfileSecurityService
	            .lockAccountManagement();

	    Customer customer = customerRepository
	            .findByIdForUpdate(id)
	            .orElseThrow(() ->
	                    new IdNotFoundException(
	                            "Customer not found"));

	    businessProfileSecurityService
	            .validateLockedSelfAccount(principal);

	    if (!customer.isActive()) {

	        throw new BadCredentialsException(
	                "Authentication failed");
	    }

	    // Update name.

	    if (request.name() != null) {

	        customer.setName(
	                validateSelfUpdateField(
	                        request.name(), "Name"));
	    }

	    // Update contact.

	    if (request.contact() != null) {

	        String contact = validateSelfUpdateField(
	                request.contact(), "Contact");

	        if (!contact.matches("^[0-9]{10}$")) {

	            throw new InvalidAccountRequestException(
	                    "Contact must contain exactly 10 digits");
	        }

	        if (!contact.equals(customer.getContact())
	                && customerRepository
	                        .existsByContact(contact)) {

	            throw new ContactAlreadyExistsException(
	                    "Contact already exists");
	        }

	        customer.setContact(contact);
	    }

	    // Update address.

	    if (request.address() != null) {

	        customer.setAddress(
	                validateSelfUpdateField(
	                        request.address(), "Address"));
	    }

	    Customer updatedCustomer =
	            customerRepository.saveAndFlush(customer);

	    return buildCustomerProfileResponse(
	            updatedCustomer,
	            "Customer updated successfully");
	}


	// 4. Validate Self-Service Fields

	private String validateSelfUpdateField(
	        String value, String fieldName) {

	    if (value == null || value.isBlank()) {

	        throw new InvalidAccountRequestException(
	                fieldName + " cannot be blank");
	    }

	    return value.trim();
	}


	// 5. Build Customer Profile Response

	private ResponseStructure<CustomerResponse>
	        buildCustomerProfileResponse(
	                Customer customer,
	                String message) {

	    CustomerResponse response = new CustomerResponse();

	    response.setId(customer.getId());
	    response.setName(customer.getName());
	    response.setEmail(customer.getEmail());
	    response.setContact(customer.getContact());
	    response.setAddress(customer.getAddress());

	    ResponseStructure<CustomerResponse> result =
	            new ResponseStructure<>();

	    result.setStatusCode(HttpStatus.OK.value());
	    result.setMessage(message);
	    result.setData(response);

	    return result;
	}
}
