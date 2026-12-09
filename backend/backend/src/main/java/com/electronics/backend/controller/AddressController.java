
package com.electronics.backend.controller;

import com.electronics.backend.dto.AddressRequest;
import com.electronics.backend.dto.AddressResponse;
import com.electronics.backend.dto.AddressUpdateRequest;
import com.electronics.backend.service.AddressService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@PreAuthorize("hasRole('CUSTOMER')")
public class AddressController {

    private final AddressService addressService;

    public AddressController(AddressService addressService) {
        this.addressService = addressService;
    }

    // Get All Addresses
    @GetMapping
    public List<AddressResponse> getAddresses(
            @AuthenticationPrincipal Jwt jwt) {

        return addressService.getAddresses(jwt.getSubject());
    }

    // Create Address
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AddressResponse createAddress(
            @Valid @RequestBody AddressRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        return addressService.createAddress(
            request,
            jwt.getSubject()
        );
    }

    // Update Address
    @PutMapping("/{id}")
    public AddressResponse updateAddress(
            @PathVariable Long id,
            @Valid @RequestBody AddressRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        return addressService.updateAddress(
            id,
            request,
            jwt.getSubject()
        );
    }

    // Set Default Address
    @PatchMapping("/{id}/default")
    public AddressResponse setDefaultAddress(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        return addressService.setDefaultAddress(
            id,
            jwt.getSubject()
        );
    }

    // Delete Address
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAddress(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        addressService.deleteAddress(
            id,
            jwt.getSubject()
        );
    }



    // Partial Update Address
    @PatchMapping("/{id}")
    public AddressResponse patchAddress(
            @PathVariable Long id,
            @Valid @RequestBody AddressUpdateRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        return addressService.patchAddress(
            id,
            request,
            jwt.getSubject()
        );
    }
}
