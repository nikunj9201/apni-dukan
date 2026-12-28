package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.dto.request.CustomerAddressRequest;
import com.apnidukan.apnidukan.dto.request.CustomerProfileUpdateRequest;
import com.apnidukan.apnidukan.dto.response.CustomerAddressResponse;
import com.apnidukan.apnidukan.dto.response.CustomerProfileResponse;
import com.apnidukan.apnidukan.security.UserPrincipal;
import com.apnidukan.apnidukan.service.CustomerProfileService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/customers/me")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerController {
    private final CustomerProfileService customerProfileService;

    public CustomerController(CustomerProfileService customerProfileService) {
        this.customerProfileService = customerProfileService;
    }

    @GetMapping
    public CustomerProfileResponse getProfile(@AuthenticationPrincipal UserPrincipal principal) {
        return customerProfileService.getProfile(principal.id());
    }

    @PutMapping
    public CustomerProfileResponse updateProfile(@AuthenticationPrincipal UserPrincipal principal,
                                                 @Valid @RequestBody CustomerProfileUpdateRequest request) {
        return customerProfileService.updateProfile(principal.id(), request);
    }

    @PostMapping("/addresses")
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerAddressResponse createAddress(@AuthenticationPrincipal UserPrincipal principal,
                                                 @Valid @RequestBody CustomerAddressRequest request) {
        return customerProfileService.createAddress(principal.id(), request);
    }

    @GetMapping("/addresses")
    public List<CustomerAddressResponse> listAddresses(@AuthenticationPrincipal UserPrincipal principal) {
        return customerProfileService.listAddresses(principal.id());
    }

    @GetMapping("/addresses/{addressId}")
    public CustomerAddressResponse getAddress(@AuthenticationPrincipal UserPrincipal principal,
                                              @PathVariable Long addressId) {
        return customerProfileService.getAddress(principal.id(), addressId);
    }

    @PutMapping("/addresses/{addressId}")
    public CustomerAddressResponse updateAddress(@AuthenticationPrincipal UserPrincipal principal,
                                                 @PathVariable Long addressId,
                                                 @Valid @RequestBody CustomerAddressRequest request) {
        return customerProfileService.updateAddress(principal.id(), addressId, request);
    }

    @DeleteMapping("/addresses/{addressId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAddress(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long addressId) {
        customerProfileService.deleteAddress(principal.id(), addressId);
    }

    @PatchMapping("/addresses/{addressId}/default")
    public CustomerAddressResponse markDefault(@AuthenticationPrincipal UserPrincipal principal,
                                               @PathVariable Long addressId) {
        return customerProfileService.markDefault(principal.id(), addressId);
    }
}
