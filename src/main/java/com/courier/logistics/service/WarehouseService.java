package com.courier.logistics.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.dto.WarehouseCapacityUpdateRequest;
import com.courier.logistics.dto.WarehousePatchRequest;
import com.courier.logistics.dto.WarehouseRequest;
import com.courier.logistics.dto.WarehouseResponse;
import com.courier.logistics.dto.WarehouseStatusUpdateRequest;
import com.courier.logistics.entity.Warehouse;
import com.courier.logistics.enums.WarehouseStatus;
import com.courier.logistics.exception.InvalidWarehouseRequestException;
import com.courier.logistics.exception.WarehouseAlreadyExistsException;
import com.courier.logistics.exception.WarehouseConflictException;
import com.courier.logistics.exception.WarehouseNotFoundException;
import com.courier.logistics.repository.WarehouseRepository;
import com.courier.logistics.repository.ShipmentRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;
    private final ShipmentRepository shipmentRepository;

    // ========== REUSABLE HELPER METHODS ==========

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id",
            "warehouseName",
            "warehouseCode",
            "city",
            "state",
            "capacity",
            "capacityWeight",
            "currentOccupancy",
            "currentWeight",
            "operationalStatus",
            "active",
            "createdAt",
            "updatedAt"
    );

    private WarehouseResponse convertToResponse(Warehouse warehouse) {

        WarehouseResponse response = new WarehouseResponse();

        response.setId(warehouse.getId());
        response.setWarehouseName(warehouse.getWarehouseName());
        response.setWarehouseCode(warehouse.getWarehouseCode());
        response.setEmail(warehouse.getEmail());
        response.setContact(warehouse.getContact());
        response.setAddress(warehouse.getAddress());
        response.setCity(warehouse.getCity());
        response.setState(warehouse.getState());
        response.setPincode(warehouse.getPincode());
        response.setCapacity(warehouse.getCapacity());
        response.setCapacityWeight(warehouse.getCapacityWeight());
        response.setCurrentOccupancy(warehouse.getCurrentOccupancy());
        response.setCurrentWeight(warehouse.getCurrentWeight());
        response.setOperationalStatus(warehouse.getOperationalStatus());
        response.setActive(warehouse.getActive());
        response.setCreatedAt(warehouse.getCreatedAt());
        response.setUpdatedAt(warehouse.getUpdatedAt());

        return response;
    }

    private List<WarehouseResponse> convertToResponseList(
            List<Warehouse> warehouses) {

        return warehouses.stream()
                .map(this::convertToResponse)
                .toList();
    }

    private <T> ResponseStructure<T> buildResponse(
            HttpStatus status, String message, T data) {

        ResponseStructure<T> structure = new ResponseStructure<>();

        structure.setStatusCode(status.value());
        structure.setMessage(message);
        structure.setData(data);

        return structure;
    }

    // ========== WAREHOUSE APIs ==========

    // 1. Create Warehouse
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<WarehouseResponse> createWarehouse(
            WarehouseRequest request) {

        String warehouseCode = normalizeWarehouseCode(request.getWarehouseCode());
        String contact = request.getContact().trim();
        String email = normalizeEmail(request.getEmail());
        validateCapacityLimits(request.getCapacity(), request.getCapacityWeight());

        if (warehouseRepository.existsByWarehouseCode(warehouseCode)) {

            throw new WarehouseAlreadyExistsException(
                    "Warehouse code already exists");
        }

        if (email != null && warehouseRepository.existsByEmail(email)) {

            throw new WarehouseAlreadyExistsException(
                    "Warehouse email already exists");
        }

        if (warehouseRepository.existsByContact(contact)) {

            throw new WarehouseAlreadyExistsException(
                    "Warehouse contact already exists");
        }

        Warehouse warehouse = new Warehouse();

        warehouse.setWarehouseName(request.getWarehouseName().trim());
        warehouse.setWarehouseCode(warehouseCode);
        warehouse.setEmail(email);
        warehouse.setContact(contact);
        warehouse.setAddress(request.getAddress().trim());
        warehouse.setCity(request.getCity().trim());
        warehouse.setState(request.getState().trim());
        warehouse.setPincode(request.getPincode().trim());
        warehouse.setCapacity(request.getCapacity());
        warehouse.setCapacityWeight(request.getCapacityWeight());

        // System-managed defaults
        warehouse.setCurrentOccupancy(0);
        warehouse.setCurrentWeight(BigDecimal.ZERO);
        warehouse.setOperationalStatus(WarehouseStatus.OPEN);
        warehouse.setActive(true);

        Warehouse savedWarehouse = warehouseRepository.saveAndFlush(warehouse);

        return buildResponse(
                HttpStatus.CREATED,
                "Warehouse created successfully",
                convertToResponse(savedWarehouse)
        );
    }

    // 2. Get All Warehouses
    @Transactional(readOnly = true)
    public ResponseStructure<List<WarehouseResponse>> getAllWarehouses() {

        List<Warehouse> warehouses = warehouseRepository.findAll();

        return buildResponse(
                HttpStatus.OK,
                "All warehouses fetched successfully",
                convertToResponseList(warehouses)
        );
    }

    // 3. Get Warehouse By ID
    @Transactional(readOnly = true)
    public ResponseStructure<WarehouseResponse> getWarehouseById(Long id) {

        Warehouse warehouse = warehouseRepository.findById(id)
                .orElseThrow(() -> new WarehouseNotFoundException(
                        "Warehouse not found with ID: " + id));

        return buildResponse(
                HttpStatus.OK,
                "Warehouse fetched successfully",
                convertToResponse(warehouse)
        );
    }

    // 4. Get Warehouse By Code
    @Transactional(readOnly = true)
    public ResponseStructure<WarehouseResponse> getWarehouseByCode(
            String warehouseCode) {

        if (warehouseCode == null || warehouseCode.isBlank()) {

            throw new InvalidWarehouseRequestException(
                    "Warehouse code cannot be empty");
        }

        String normalizedCode = warehouseCode.trim()
                .toUpperCase(Locale.ROOT);

        if (normalizedCode.length() > 30) {

            throw new InvalidWarehouseRequestException(
                    "Warehouse code cannot exceed 30 characters");
        }

        Warehouse warehouse = warehouseRepository
                .findByWarehouseCode(normalizedCode)
                .orElseThrow(() -> new WarehouseNotFoundException(
                        "Warehouse not found with code: " + normalizedCode));

        return buildResponse(
                HttpStatus.OK,
                "Warehouse fetched successfully",
                convertToResponse(warehouse)
        );
    }

     // 5. Get Warehouses By City
     @Transactional(readOnly = true)
     public ResponseStructure<List<WarehouseResponse>> getWarehousesByCity(
             String city) {

         if (city == null || city.isBlank()) {
    
             throw new InvalidWarehouseRequestException(
                     "City name cannot be empty");
         }

         String normalizedCity = city.trim();

         if (normalizedCity.length() > 100) {
    
             throw new InvalidWarehouseRequestException(
                     "City name cannot exceed 100 characters");
         }

         List<Warehouse> warehouses =
                 warehouseRepository.findByCityIgnoreCase(normalizedCity);

         if (warehouses.isEmpty()) {
    
             return buildResponse(
                     HttpStatus.OK,
                     "No warehouses found in city: " + normalizedCity,
                     convertToResponseList(warehouses)
             );
         }

         return buildResponse(
                 HttpStatus.OK,
                 "Warehouses fetched successfully",
                 convertToResponseList(warehouses)
         );
     }

    // 6. Get Warehouses By Operational Status
    @Transactional(readOnly = true)
    public ResponseStructure<List<WarehouseResponse>> getWarehousesByOperationalStatus(
            String status) {

        WarehouseStatus operationalStatus = parseWarehouseStatus(status);

        List<Warehouse> warehouses = warehouseRepository
                .findByOperationalStatus(operationalStatus);

        String message = warehouses.isEmpty()
                ? "No warehouses found with status: " + operationalStatus
                : "Warehouses fetched successfully";

        return buildResponse(
                HttpStatus.OK,
                message,
                convertToResponseList(warehouses)
        );
    }

    // 7. Get Active Warehouses
    @Transactional(readOnly = true)
    public ResponseStructure<List<WarehouseResponse>> getActiveWarehouses() {

        List<Warehouse> warehouses =
                warehouseRepository.findByActiveTrue();

        String message = warehouses.isEmpty()
                ? "No active warehouses found"
                : "Active warehouses fetched successfully";

        return buildResponse(
                HttpStatus.OK,
                message,
                convertToResponseList(warehouses)
        );
    }

    // 8. Get Warehouses By Available Capacity
    @Transactional(readOnly = true)
    public ResponseStructure<List<WarehouseResponse>> getWarehousesByAvailableCapacity(
            Integer requiredPackages, BigDecimal requiredWeight) {

        if (requiredPackages == null || requiredPackages <= 0) {

            throw new InvalidWarehouseRequestException(
                    "Required package count must be greater than zero");
        }

        if (requiredWeight == null
                || requiredWeight.compareTo(new BigDecimal("0.01")) < 0) {

            throw new InvalidWarehouseRequestException(
                    "Required weight must be at least 0.01 kg");
        }

        BigDecimal normalizedWeight = requiredWeight.stripTrailingZeros();

        if (normalizedWeight.scale() > 2) {

            throw new InvalidWarehouseRequestException(
                    "Required weight cannot exceed 2 decimal places");
        }

        if (requiredWeight.compareTo(
                new BigDecimal("9999999999.99")) > 0) {

            throw new InvalidWarehouseRequestException(
                    "Required weight exceeds the maximum supported limit");
        }

        List<Warehouse> warehouses = warehouseRepository
                .findWarehousesWithAvailableCapacity(
                        WarehouseStatus.OPEN,
                        requiredPackages,
                        requiredWeight
                );

        String message = warehouses.isEmpty()
                ? "No warehouses found with sufficient available capacity"
                : "Warehouses with available capacity fetched successfully";

        return buildResponse(
                HttpStatus.OK,
                message,
                convertToResponseList(warehouses)
        );
    }

    // 9. Pagination and Sorting
    @Transactional(readOnly = true)
    public ResponseStructure<Page<WarehouseResponse>> getWarehousesWithPaginationAndSorting(
            int page, int size, String sortBy, String sortDirection) {

        if (page < 0) {

            throw new InvalidWarehouseRequestException(
                    "Page number cannot be negative");
        }

        if (size < 1 || size > 100) {

            throw new InvalidWarehouseRequestException(
                    "Page size must be between 1 and 100");
        }

        if (sortBy == null || sortBy.isBlank()) {

            throw new InvalidWarehouseRequestException(
                    "Sorting field cannot be empty");
        }

        sortBy = sortBy.trim();

        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {

            throw new InvalidWarehouseRequestException(
                    "Invalid sorting field: " + sortBy);
        }

        if (sortDirection == null || sortDirection.isBlank()) {

            throw new InvalidWarehouseRequestException(
                    "Sorting direction cannot be empty");
        }

        Sort.Direction direction;

        try {

            direction = Sort.Direction.valueOf(
                    sortDirection.trim().toUpperCase(Locale.ROOT));

        } catch (IllegalArgumentException ex) {

            throw new InvalidWarehouseRequestException(
                    "Invalid sorting direction. Allowed values: ASC, DESC");
        }

        Sort sort = Sort.by(direction, sortBy);

        // Ensure consistent ordering for equal values
        if (!sortBy.equals("id")) {

            sort = sort.and(Sort.by(Sort.Direction.ASC, "id"));
        }

        Pageable pageable = PageRequest.of(page, size, sort);

        Page<Warehouse> warehousePage =
                warehouseRepository.findAll(pageable);

        Page<WarehouseResponse> responsePage =
                warehousePage.map(this::convertToResponse);

        String message = responsePage.isEmpty()
                ? "No warehouses found for the requested page"
                : "Warehouses fetched successfully with pagination and sorting";

        return buildResponse(
                HttpStatus.OK,
                message,
                responsePage
        );
    }

// ============= 10. Updation ==========

    private Warehouse getActiveWarehouseForUpdate(Long id) {

        Warehouse warehouse = lockWarehouseForUpdate(id);

        if (!Boolean.TRUE.equals(warehouse.getActive())) {

            throw new WarehouseConflictException(
                    "Inactive warehouse cannot be updated");
        }

        return warehouse;
    }

    private void validateUniqueWarehouseDetails(
            Long id, String warehouseCode,
            String email, String contact) {

        if (warehouseRepository.existsByWarehouseCodeAndIdNot(
                warehouseCode, id)) {

            throw new WarehouseAlreadyExistsException(
                    "Warehouse code already exists");
        }

        if (email != null &&
                warehouseRepository.existsByEmailAndIdNot(email, id)) {

            throw new WarehouseAlreadyExistsException(
                    "Warehouse email already exists");
        }

        if (warehouseRepository.existsByContactAndIdNot(contact, id)) {

            throw new WarehouseAlreadyExistsException(
                    "Warehouse contact already exists");
        }
    }

    private void validateWarehouseCapacity(
            Warehouse warehouse,
            Integer capacity,
            BigDecimal capacityWeight) {

        validateCapacityLimits(capacity, capacityWeight);
    validateInventoryState(warehouse);

    if (capacity < warehouse.getCurrentOccupancy()) {

            throw new WarehouseConflictException(
                    "Package capacity cannot be less than current occupancy: "
                    + warehouse.getCurrentOccupancy());
        }

        if (capacityWeight.compareTo(warehouse.getCurrentWeight()) < 0) {

            throw new WarehouseConflictException(
                    "Weight capacity cannot be less than current weight: "
                    + warehouse.getCurrentWeight() + " kg");
        }
    }

    private String normalizeRequiredField(
            String value, String fieldName, int maxLength) {

        if (value == null || value.isBlank()) {

            throw new InvalidWarehouseRequestException(
                    fieldName + " cannot be empty");
        }

        String normalizedValue = value.trim();

        if (normalizedValue.length() > maxLength) {

            throw new InvalidWarehouseRequestException(
                    fieldName + " cannot exceed "
                    + maxLength + " characters");
        }

        return normalizedValue;
    }

    private String normalizeWarehouseCode(String warehouseCode) {

        String normalizedCode = normalizeRequiredField(
                warehouseCode, "Warehouse code", 30)
                .toUpperCase(Locale.ROOT);

        if (normalizedCode.length() > 30) {

            throw new InvalidWarehouseRequestException(
                    "Warehouse code cannot exceed 30 characters");
        }

        return normalizedCode;
    }

    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {
            return null;
        }

        return email.trim().toLowerCase(Locale.ROOT);
    }

    // 10. PUT Update Warehouse
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<WarehouseResponse> replaceWarehouse(
            Long id, WarehouseRequest request) {

        Warehouse warehouse = getActiveWarehouseForUpdate(id);

        String warehouseCode =
                normalizeWarehouseCode(request.getWarehouseCode());

        String email = normalizeEmail(request.getEmail());

        String contact = request.getContact().trim();

        validateUniqueWarehouseDetails(
                id, warehouseCode, email, contact);

        validateWarehouseCapacity(
                warehouse,
                request.getCapacity(),
                request.getCapacityWeight());

        warehouse.setWarehouseName(
                normalizeRequiredField(
                        request.getWarehouseName(), "Warehouse name", 100));

        warehouse.setWarehouseCode(warehouseCode);
        warehouse.setEmail(email);
        warehouse.setContact(contact);

        warehouse.setAddress(
                normalizeRequiredField(
                        request.getAddress(), "Address", 255));

        warehouse.setCity(
                normalizeRequiredField(
                        request.getCity(), "City", 100));

        warehouse.setState(
                normalizeRequiredField(
                        request.getState(), "State", 100));

        warehouse.setPincode(request.getPincode().trim());
        warehouse.setCapacity(request.getCapacity());
        warehouse.setCapacityWeight(request.getCapacityWeight());

        // Preserve system-managed fields:
        // currentOccupancy, currentWeight, operationalStatus,
        // active and createdAt

        return saveAndBuildWarehouseResponse(warehouse, "Warehouse updated successfully");
    }

    // 11. PATCH Update Warehouse
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<WarehouseResponse> updateWarehouse(
            Long id, WarehousePatchRequest request) {

        Warehouse warehouse = getActiveWarehouseForUpdate(id);

        if (request.getWarehouseName() == null
                && request.getWarehouseCode() == null
                && request.getEmail() == null
                && request.getContact() == null
                && request.getAddress() == null
                && request.getCity() == null
                && request.getState() == null
                && request.getPincode() == null
                && request.getCapacity() == null
                && request.getCapacityWeight() == null) {

            throw new InvalidWarehouseRequestException(
                    "At least one field must be provided for update");
        }

        String warehouseCode = request.getWarehouseCode() != null
                ? normalizeWarehouseCode(request.getWarehouseCode())
                : warehouse.getWarehouseCode();

        String email = request.getEmail() != null
                ? normalizeEmail(request.getEmail())
                : warehouse.getEmail();

        String contact = request.getContact() != null
                ? request.getContact().trim()
                : warehouse.getContact();

        Integer capacity = request.getCapacity() != null
                ? request.getCapacity()
                : warehouse.getCapacity();

        BigDecimal capacityWeight = request.getCapacityWeight() != null
                ? request.getCapacityWeight()
                : warehouse.getCapacityWeight();

        validateUniqueWarehouseDetails(
                id, warehouseCode, email, contact);

        validateWarehouseCapacity(
                warehouse, capacity, capacityWeight);

        if (request.getWarehouseName() != null) {

            warehouse.setWarehouseName(
                    normalizeRequiredField(
                            request.getWarehouseName(),
                            "Warehouse name", 100));
        }

        if (request.getWarehouseCode() != null) {
            warehouse.setWarehouseCode(warehouseCode);
        }

        if (request.getEmail() != null) {
            warehouse.setEmail(email);
        }

        if (request.getContact() != null) {
            warehouse.setContact(contact);
        }

        if (request.getAddress() != null) {

            warehouse.setAddress(
                    normalizeRequiredField(
                            request.getAddress(), "Address", 255));
        }

        if (request.getCity() != null) {

            warehouse.setCity(
                    normalizeRequiredField(
                            request.getCity(), "City", 100));
        }

        if (request.getState() != null) {

            warehouse.setState(
                    normalizeRequiredField(
                            request.getState(), "State", 100));
        }

        if (request.getPincode() != null) {
            warehouse.setPincode(request.getPincode().trim());
        }

        if (request.getCapacity() != null) {
            warehouse.setCapacity(capacity);
        }

        if (request.getCapacityWeight() != null) {
            warehouse.setCapacityWeight(capacityWeight);
        }

        return saveAndBuildWarehouseResponse(warehouse, "Warehouse partially updated successfully");
    }

    private WarehouseStatus parseWarehouseStatus(String status) {

        if (status == null || status.isBlank()) {

            throw new InvalidWarehouseRequestException(
                    "Operational status cannot be empty");
        }

        try {

            return WarehouseStatus.valueOf(
                    status.trim().toUpperCase(Locale.ROOT));

        } catch (IllegalArgumentException ex) {

            throw new InvalidWarehouseRequestException(
                    "Invalid operational status. Allowed values: "
                    + "OPEN, CLOSED, MAINTENANCE");
        }
    }

    // 12. Update Warehouse Operational Status
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<WarehouseResponse> updateWarehouseOperationalStatus(
            Long id, WarehouseStatusUpdateRequest request) {

        Warehouse warehouse = getActiveWarehouseForUpdate(id);

        WarehouseStatus operationalStatus =
                parseWarehouseStatus(request.getOperationalStatus());

        validateInventoryState(warehouse);
    if (operationalStatus == WarehouseStatus.CLOSED && hasInventory(warehouse)) {
        throw new WarehouseConflictException(
                "Warehouse cannot be closed because it contains inventory");
    }

        if (warehouse.getOperationalStatus() == operationalStatus) {

            return buildResponse(
                    HttpStatus.OK,
                    "Warehouse already has the requested operational status",
                    convertToResponse(warehouse)
            );
        }

        warehouse.setOperationalStatus(operationalStatus);

        return saveAndBuildWarehouseResponse(warehouse, "Warehouse operational status updated successfully");
    }

    // 13. Update Warehouse Capacity
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<WarehouseResponse> updateWarehouseCapacity(
            Long id, WarehouseCapacityUpdateRequest request) {

        Warehouse warehouse = getActiveWarehouseForUpdate(id);

        if (request.getCapacity() == null
                && request.getCapacityWeight() == null) {

            throw new InvalidWarehouseRequestException(
                    "At least one capacity field must be provided");
        }

        Integer capacity = request.getCapacity() != null
                ? request.getCapacity()
                : warehouse.getCapacity();

        BigDecimal capacityWeight = request.getCapacityWeight() != null
                ? request.getCapacityWeight()
                : warehouse.getCapacityWeight();

        validateWarehouseCapacity(
                warehouse, capacity, capacityWeight);

        warehouse.setCapacity(capacity);

        warehouse.setCapacityWeight(capacityWeight);

        return saveAndBuildWarehouseResponse(warehouse, "Warehouse capacity updated successfully");
    }

    //======= Delete =============

    // 14. Soft Delete Warehouse
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResponseStructure<WarehouseResponse> deleteWarehouse(Long id) {

        Warehouse warehouse = lockWarehouseForUpdate(id);

        if (!Boolean.TRUE.equals(warehouse.getActive())) {

            throw new WarehouseConflictException(
                    "Warehouse is already inactive");
        }

        validateInventoryState(warehouse);

        if (warehouse.getCurrentOccupancy() > 0) {

            throw new WarehouseConflictException(
                    "Warehouse cannot be deleted because it contains packages");
        }

        if (warehouse.getCurrentWeight().compareTo(BigDecimal.ZERO) > 0) {

            throw new WarehouseConflictException(
                    "Warehouse cannot be deleted because it contains occupied weight");
        }

        if (shipmentRepository.existsByWarehouse_Id(id)) {
            throw new WarehouseConflictException(
                    "Warehouse cannot be deleted because shipments are associated with it");
        }

        warehouse.setActive(false);
        warehouse.setOperationalStatus(WarehouseStatus.CLOSED);

        return saveAndBuildWarehouseResponse(warehouse, "Warehouse deleted successfully");
    }

    private Warehouse lockWarehouseForUpdate(Long id) {
        if (id == null || id <= 0) {
            throw new InvalidWarehouseRequestException(
                    "Warehouse ID must be greater than zero");
        }
        return warehouseRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new WarehouseNotFoundException(
                        "Warehouse not found with ID: " + id));
    }

    private void validateCapacityLimits(Integer capacity, BigDecimal capacityWeight) {
    if (capacity == null || capacity <= 0) {

            throw new InvalidWarehouseRequestException(
                    "Package capacity must be greater than zero");
        }

        if (capacityWeight == null ||
                capacityWeight.compareTo(new BigDecimal("0.01")) < 0) {

            throw new InvalidWarehouseRequestException(
                    "Weight capacity must be at least 0.01 kg");
        }

        if (capacityWeight.stripTrailingZeros().scale() > 2 ||
                capacityWeight.compareTo(
                        new BigDecimal("9999999999.99")) > 0) {

            throw new InvalidWarehouseRequestException(
                    "Weight capacity exceeds supported precision");
        }

        }

    private void validateInventoryState(Warehouse warehouse) {
        if (warehouse.getCurrentOccupancy() == null
                || warehouse.getCurrentWeight() == null
                || warehouse.getCurrentOccupancy() < 0
                || warehouse.getCurrentWeight().signum() < 0) {
            throw new WarehouseConflictException("Warehouse inventory state is invalid");
        }
    }

    private boolean hasInventory(Warehouse warehouse) {
        return warehouse.getCurrentOccupancy() > 0
                || warehouse.getCurrentWeight().signum() > 0;
    }

    private ResponseStructure<WarehouseResponse> saveAndBuildWarehouseResponse(
            Warehouse warehouse, String message) {
        Warehouse saved = warehouseRepository.saveAndFlush(warehouse);
        return buildResponse(HttpStatus.OK, message, convertToResponse(saved));
    }
}
