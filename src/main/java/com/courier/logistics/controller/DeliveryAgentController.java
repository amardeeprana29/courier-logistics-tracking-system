package com.courier.logistics.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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

import com.courier.logistics.dto.DeliveryAgentAvailabilityRequest;
import com.courier.logistics.dto.DeliveryAgentRatingRequest;
import com.courier.logistics.dto.DeliveryAgentRequest;
import com.courier.logistics.dto.DeliveryAgentResponse;
import com.courier.logistics.dto.DeliveryAgentUpdateRequest;
import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.service.DeliveryAgentService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
@RestController
@RequestMapping("/api/delivery-agents")
@RequiredArgsConstructor
@PreAuthorize("@businessAccessPolicy.isStaff(authentication)")
public class DeliveryAgentController {
	
	public final DeliveryAgentService deliveryAgentService;
	
	// 1. Create Delivery Agent 
	 @PostMapping
	    public ResponseEntity<ResponseStructure<DeliveryAgentResponse>> createDeliveryAgent(
	            @Valid @RequestBody DeliveryAgentRequest request) {

	        ResponseStructure<DeliveryAgentResponse> response =
	                deliveryAgentService.createDeliveryAgent(request);

	        return new ResponseEntity<>(response, HttpStatus.CREATED);
	    }

	// 2. Get All Delivery Agents
	 @GetMapping
	 public ResponseEntity<ResponseStructure<List<DeliveryAgentResponse>>> getAllDeliveryAgents() {

	     ResponseStructure<List<DeliveryAgentResponse>> response =
	             deliveryAgentService.getAllDeliveryAgents();

	     return new ResponseEntity<>(response, HttpStatus.OK);
	 }
	 
	// 3. Get Delivery Agent By ID
	 @GetMapping("/{id}")
	 @PreAuthorize("@businessAccessPolicy.isStaffOrDeliveryAgent(authentication)")
	 public ResponseEntity<ResponseStructure<DeliveryAgentResponse>>
	         getDeliveryAgentById(
	                 @PathVariable Long id,
	                 @AuthenticationPrincipal
	                 AccountPrincipal principal) {

	     ResponseStructure<DeliveryAgentResponse> response =
	             deliveryAgentService
	                 .getAuthorizedDeliveryAgentById(
	                         id, principal);

	     return new ResponseEntity<>(
	             response, HttpStatus.OK);
	 }
	 
	// 4. Get Delivery Agent By Email
	 @GetMapping("/email/{email}")
	 public ResponseEntity<ResponseStructure<DeliveryAgentResponse>> getDeliveryAgentByEmail(
	         @PathVariable String email) {

	     ResponseStructure<DeliveryAgentResponse> response =
	             deliveryAgentService.getDeliveryAgentByEmail(email);

	     return new ResponseEntity<>(response, HttpStatus.OK);
	 }
	 
	// 5. Get Delivery Agent By Contact
	 @GetMapping("/contact/{contact}")
	 public ResponseEntity<ResponseStructure<DeliveryAgentResponse>> getDeliveryAgentByContact(
	         @PathVariable String contact) {

	     ResponseStructure<DeliveryAgentResponse> response =
	             deliveryAgentService.getDeliveryAgentByContact(contact);

	     return new ResponseEntity<>(response, HttpStatus.OK);
	 }
	 
	// 6. Get Delivery Agent By Vehicle Number
	 @GetMapping("/vehicle/{vehicleNumber}")
	 public ResponseEntity<ResponseStructure<DeliveryAgentResponse>> getDeliveryAgentByVehicleNumber(
	         @PathVariable String vehicleNumber) {

	     ResponseStructure<DeliveryAgentResponse> response =
	             deliveryAgentService.getDeliveryAgentByVehicleNumber(vehicleNumber);

	     return new ResponseEntity<>(response, HttpStatus.OK);
	 }
	 
	// 7. Get Delivery Agents By Rating Greater Than
	 @GetMapping("/rating/greater-than/{rating}")
	 public ResponseEntity<ResponseStructure<List<DeliveryAgentResponse>>> getDeliveryAgentsByRatingGreaterThan(
	         @PathVariable Double rating) {

	     ResponseStructure<List<DeliveryAgentResponse>> response =
	             deliveryAgentService.getDeliveryAgentsByRatingGreaterThan(rating);

	     return new ResponseEntity<>(response, HttpStatus.OK);
	 }
	 
	// 8. Get Delivery Agents Sorted By Rating
	 @GetMapping("/sort-by-rating")
	 public ResponseEntity<ResponseStructure<List<DeliveryAgentResponse>>> getDeliveryAgentsSortedByRating(
	         @RequestParam(defaultValue = "desc") String direction) {

	     ResponseStructure<List<DeliveryAgentResponse>> response =
	             deliveryAgentService.getDeliveryAgentsSortedByRating(direction);

	     return new ResponseEntity<>(response, HttpStatus.OK);
	 }
	 
	// 9. PUT Update Delivery Agent
	 @PutMapping("/{id}")
	 public ResponseEntity<ResponseStructure<DeliveryAgentResponse>> updateDeliveryAgent(
	         @PathVariable Long id,
	         @Valid @RequestBody DeliveryAgentRequest request) {

	     ResponseStructure<DeliveryAgentResponse> response =
	             deliveryAgentService.updateDeliveryAgent(id, request);

	     return new ResponseEntity<>(response, HttpStatus.OK);
	 }
	 
	// 10. PATCH Update Delivery Agent
	 @PatchMapping("/{id}")
	 @PreAuthorize("@businessAccessPolicy.isStaffOrDeliveryAgent(authentication)")
	 public ResponseEntity<ResponseStructure<DeliveryAgentResponse>>
	         patchDeliveryAgent(
	                 @PathVariable Long id,
	                 @Valid @RequestBody
	                 DeliveryAgentUpdateRequest request,
	                 @AuthenticationPrincipal
	                 AccountPrincipal principal) {

	     ResponseStructure<DeliveryAgentResponse> response =
	             deliveryAgentService
	                 .patchAuthorizedDeliveryAgent(
	                         id, request, principal);

	     return new ResponseEntity<>(
	             response, HttpStatus.OK);
	 }
	 

	// 11. Update Delivery Agent Availability
	 @PatchMapping("/{id}/availability")
	 @PreAuthorize("@businessAccessPolicy.isStaffOrDeliveryAgent(authentication)")
	 public ResponseEntity<ResponseStructure<DeliveryAgentResponse>>
	         updateAvailability(
	                 @PathVariable Long id,
	                 @Valid @RequestBody
	                 DeliveryAgentAvailabilityRequest request,
	                 @AuthenticationPrincipal
	                 AccountPrincipal principal) {

	     ResponseStructure<DeliveryAgentResponse> response =
	             deliveryAgentService
	                 .updateAuthorizedAvailability(
	                         id, request, principal);

	     return new ResponseEntity<>(
	             response, HttpStatus.OK);
	 }
	
	
	 // 12.  Update Delivery Agent Rating
	@PatchMapping("/{id}/rating")
	public ResponseEntity<ResponseStructure<DeliveryAgentResponse>> updateDeliveryAgentRating(
	        @PathVariable Long id,
	        @Valid @RequestBody DeliveryAgentRatingRequest request) {

	    ResponseStructure<DeliveryAgentResponse> response =
	            deliveryAgentService.updateDeliveryAgentRating(id, request);

	    return new ResponseEntity<>(response, HttpStatus.OK);
	}
	
	
	// 13. Delete Delivery Agent
	@DeleteMapping("/{id}")
	public ResponseEntity<ResponseStructure<String>> softDeleteDeliveryAgent(
	        @PathVariable Long id) {

	    ResponseStructure<String> response =
	            deliveryAgentService.softDeleteDeliveryAgent(id);

	    return new ResponseEntity<>(response, HttpStatus.OK);
	}

}
