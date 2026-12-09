
package com.electronics.backend.mapper;

import com.electronics.backend.dto.AddressRequest;
import com.electronics.backend.dto.AddressResponse;
import com.electronics.backend.dto.AddressUpdateRequest;
import com.electronics.backend.entity.Address;
import com.electronics.backend.entity.User;

import org.springframework.stereotype.Component;

@Component
public class AddressMapper {

    public Address toEntity(AddressRequest request, User user) {

        Address address = new Address();

        address.setUser(user);
        updateEntity(address, request);

        return address;
    }

    public void updateEntity(
            Address address,
            AddressRequest request) {

        address.setFullName(request.fullName().trim());
        address.setPhone(request.phone().trim());
        address.setAddressLine(request.addressLine().trim());
        address.setArea(trimToNull(request.area()));
        address.setCity(request.city().trim());
        address.setDistrict(request.district().trim());
        address.setDivision(trimToNull(request.division()));
        address.setPostalCode(trimToNull(request.postalCode()));
        address.setCountry(request.country().trim());
        address.setDefault(request.isDefault());
    }

    public AddressResponse toResponse(Address address) {

        return new AddressResponse(
            address.getId(),
            address.getFullName(),
            address.getPhone(),
            address.getAddressLine(),
            address.getArea(),
            address.getCity(),
            address.getDistrict(),
            address.getDivision(),
            address.getPostalCode(),
            address.getCountry(),
            address.isDefault(),
            address.getCreatedAt(),
            address.getUpdatedAt()
        );
    }

    private String trimToNull(String value) {

        return value == null || value.isBlank()
            ? null
            : value.trim();
    }


    // Partial Update Address
    public void patchEntity(
            Address address,
            AddressUpdateRequest request) {

        if (request.fullName() != null) {
            address.setFullName(request.fullName().trim());
        }

        if (request.phone() != null) {
            address.setPhone(request.phone().trim());
        }

        if (request.addressLine() != null) {
            address.setAddressLine(request.addressLine().trim());
        }

        if (request.area() != null) {
            address.setArea(trimToNull(request.area()));
        }

        if (request.city() != null) {
            address.setCity(request.city().trim());
        }

        if (request.district() != null) {
            address.setDistrict(request.district().trim());
        }

        if (request.division() != null) {
            address.setDivision(trimToNull(request.division()));
        }

        if (request.postalCode() != null) {
            address.setPostalCode(trimToNull(request.postalCode()));
        }

        if (request.country() != null) {
            address.setCountry(request.country().trim());
        }
    }
}
