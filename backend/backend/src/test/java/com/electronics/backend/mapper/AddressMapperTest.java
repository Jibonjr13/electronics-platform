
package com.electronics.backend.mapper;

import com.electronics.backend.dto.AddressRequest;
import com.electronics.backend.dto.AddressUpdateRequest;
import com.electronics.backend.entity.Address;
import com.electronics.backend.entity.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AddressMapperTest {

    private AddressMapper addressMapper;
    private User user;

    @BeforeEach
    void setUp() {
        addressMapper = new AddressMapper();
        user = new User();
        user.setId(10L);
    }

    @Test
    void shouldConvertRequestToEntityAndTrimValues() {

        AddressRequest request = new AddressRequest(
                " Jibon ",
                " 01712345678 ",
                " Road 1 ",
                " Dhanmondi ",
                " Dhaka ",
                " Dhaka ",
                " Dhaka ",
                " 1205 ",
                " Bangladesh ",
                true
        );

        Address address = addressMapper.toEntity(request, user);

        assertSame(user, address.getUser());
        assertEquals("Jibon", address.getFullName());
        assertEquals("01712345678", address.getPhone());
        assertEquals("Road 1", address.getAddressLine());
        assertEquals("Dhanmondi", address.getArea());
        assertEquals("Dhaka", address.getCity());
        assertEquals("Dhaka", address.getDistrict());
        assertEquals("Dhaka", address.getDivision());
        assertEquals("1205", address.getPostalCode());
        assertEquals("Bangladesh", address.getCountry());
        assertTrue(address.isDefault());
    }

    @Test
    void shouldConvertBlankOptionalFieldsToNull() {

        AddressRequest request = new AddressRequest(
                "Jibon",
                "01712345678",
                "Road 1",
                " ",
                "Dhaka",
                "Dhaka",
                "",
                " ",
                "Bangladesh",
                false
        );

        Address address = addressMapper.toEntity(request, user);

        assertNull(address.getArea());
        assertNull(address.getDivision());
        assertNull(address.getPostalCode());
    }

    @Test
    void shouldUpdateOnlyProvidedFieldsDuringPatch() {

        Address address = new Address();
        address.setFullName("Jibon");
        address.setPhone("01712345678");
        address.setAddressLine("Road 1");
        address.setArea("Dhanmondi");
        address.setCity("Dhaka");
        address.setDistrict("Dhaka");
        address.setCountry("Bangladesh");

        AddressUpdateRequest request = new AddressUpdateRequest(
                null,
                null,
                null,
                "Mirpur",
                null,
                null,
                null,
                null,
                null
        );

        addressMapper.patchEntity(address, request);

        assertEquals("Mirpur", address.getArea());
        assertEquals("Jibon", address.getFullName());
        assertEquals("01712345678", address.getPhone());
        assertEquals("Road 1", address.getAddressLine());
        assertEquals("Dhaka", address.getCity());
        assertEquals("Dhaka", address.getDistrict());
        assertEquals("Bangladesh", address.getCountry());
    }

    @Test
    void shouldConvertBlankPatchFieldsToNull() {

        Address address = new Address();
        address.setArea("Dhanmondi");

        AddressUpdateRequest request = new AddressUpdateRequest(
                null, null, null,
                "",
                null, null, null, null, null
        );

        addressMapper.patchEntity(address, request);

        assertNull(address.getArea());
    }
}
