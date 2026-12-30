
package com.courier.logistics.controller;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import com.courier.logistics.dto.AccountCreateRequest;
import com.courier.logistics.dto.AccountPasswordResetRequest;
import com.courier.logistics.dto.AccountResponse;
import com.courier.logistics.dto.ResponseStructure;
import com.courier.logistics.security.AccountPrincipal;
import com.courier.logistics.service.AccountManagementService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AccountManagementController {

    private final AccountManagementService
            accountManagementService;


    // =====================================================
    // API 1 - Create Account
    // =====================================================

    @PostMapping
    public ResponseEntity<ResponseStructure<AccountResponse>>
            createAccount(
                    @Valid @RequestBody
                    AccountCreateRequest request,

                    @AuthenticationPrincipal
                    AccountPrincipal principal) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(accountManagementService
                        .createAccount(request, principal));
    }


    // =====================================================
    // API 2 - Get All Accounts
    // =====================================================

    @GetMapping
    public ResponseEntity<
            ResponseStructure<Page<AccountResponse>>>
            getAllAccounts(

                    @RequestParam(defaultValue = "0")
                    int pageNumber,

                    @RequestParam(defaultValue = "10")
                    int pageSize,

                    @RequestParam(defaultValue = "id")
                    String sortBy,

                    @RequestParam(defaultValue = "asc")
                    String direction,

                    @AuthenticationPrincipal
                    AccountPrincipal principal) {

        return ResponseEntity.ok(
                accountManagementService.getAllAccounts(
                        pageNumber,
                        pageSize,
                        sortBy,
                        direction,
                        principal));
    }


    // =====================================================
    // API 3 - Get Account By ID
    // =====================================================

    @GetMapping("/{id}")
    public ResponseEntity<ResponseStructure<AccountResponse>>
            getAccountById(

                    @PathVariable Long id,

                    @AuthenticationPrincipal
                    AccountPrincipal principal) {

        return ResponseEntity.ok(
                accountManagementService.getAccountById(
                        id,
                        principal));
    }


    // =====================================================
    // API 4 - Activate Account
    // =====================================================

    @PatchMapping("/{id}/activate")
    public ResponseEntity<ResponseStructure<AccountResponse>>
            activateAccount(

                    @PathVariable Long id,

                    @AuthenticationPrincipal
                    AccountPrincipal principal) {

        return ResponseEntity.ok(
                accountManagementService.activateAccount(
                        id,
                        principal));
    }


    // =====================================================
    // API 5 - Deactivate Account
    // =====================================================

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<ResponseStructure<AccountResponse>>
            deactivateAccount(

                    @PathVariable Long id,

                    @AuthenticationPrincipal
                    AccountPrincipal principal) {

        return ResponseEntity.ok(
                accountManagementService.deactivateAccount(
                        id,
                        principal));
    }


    // =====================================================
    // API 6 - Reset Account Password
    // =====================================================

    @PatchMapping("/{id}/reset-password")
    public ResponseEntity<ResponseStructure<AccountResponse>>
            resetPassword(

                    @PathVariable Long id,

                    @Valid @RequestBody
                    AccountPasswordResetRequest request,

                    @AuthenticationPrincipal
                    AccountPrincipal principal) {

        return ResponseEntity.ok(
                accountManagementService.resetPassword(
                        id,
                        request,
                        principal));
    }
}
