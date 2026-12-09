
package com.electronics.backend.service;

import com.electronics.backend.dto.AddressRequest;
import com.electronics.backend.dto.AddressResponse;
import com.electronics.backend.dto.AddressUpdateRequest;
import com.electronics.backend.entity.Address;
import com.electronics.backend.entity.User;
import com.electronics.backend.mapper.AddressMapper;
import com.electronics.backend.repository.AddressRepository;
import com.electronics.backend.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AddressServiceTest {

    @Mock
    private AddressRepository addressRepository;

    @Mock
    private UserRepository userRepository;

    private AddressService addressService;

    private User user;

    @BeforeEach
    void setUp() {

        addressService = new AddressService(
                addressRepository,
                userRepository,
                new AddressMapper()
        );

        user = new User();
        user.setId(10L);
        user.setEmail("jibon@example.com");
    }

    @Test
    void shouldMakeFirstAddressDefaultAutomatically() {

        when(userRepository.findByEmailForUpdate(user.getEmail()))
                .thenReturn(Optional.of(user));

        when(addressRepository
                .findAllByUserIdOrderByIsDefaultDescCreatedAtDesc(10L))
                .thenReturn(List.of());

        when(addressRepository.save(any(Address.class)))
                .thenAnswer(invocation -> {
                    Address address = invocation.getArgument(0);
                    address.setId(1L);
                    return address;
                });

        AddressResponse response = addressService.createAddress(
                createRequest(false),
                user.getEmail()
        );

        assertTrue(response.isDefault());
        assertEquals(1L, response.id());

        verify(addressRepository).save(any(Address.class));
    }

    @Test
    void shouldPatchOnlyProvidedFields() {

        Address address = createAddress(1L, user, true);

        when(userRepository.findByEmailForUpdate(user.getEmail()))
                .thenReturn(Optional.of(user));

        when(addressRepository.findByIdAndUserId(1L, 10L))
                .thenReturn(Optional.of(address));

        when(addressRepository.save(any(Address.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AddressUpdateRequest request = new AddressUpdateRequest(
                null, null, null,
                "Mirpur",
                null, null, null, null, null
        );

        AddressResponse response = addressService.patchAddress(
                1L,
                request,
                user.getEmail()
        );

        assertEquals("Mirpur", response.area());
        assertEquals("Dhaka", response.city());
        assertEquals("Jibon", response.fullName());

        verify(addressRepository).save(address);
    }

    @Test
    void shouldNotAllowUpdatingAnotherUsersAddress() {

        when(userRepository.findByEmailForUpdate(user.getEmail()))
                .thenReturn(Optional.of(user));

        when(addressRepository.findByIdAndUserId(99L, 10L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> addressService.patchAddress(
                        99L,
                        new AddressUpdateRequest(
                                null, null, null, "Mirpur",
                                null, null, null, null, null
                        ),
                        user.getEmail()
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(addressRepository, never()).save(any());
    }

    @Test
    void shouldSetSelectedAddressAsDefault() {

        Address oldDefault = createAddress(1L, user, true);
        Address selected = createAddress(2L, user, false);

        when(userRepository.findByEmailForUpdate(user.getEmail()))
                .thenReturn(Optional.of(user));

        when(addressRepository.findByIdAndUserId(2L, 10L))
                .thenReturn(Optional.of(selected));

        when(addressRepository
                .findAllByUserIdOrderByIsDefaultDescCreatedAtDesc(10L))
                .thenReturn(List.of(oldDefault, selected));

        when(addressRepository.save(any(Address.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AddressResponse response = addressService.setDefaultAddress(
                2L,
                user.getEmail()
        );

        assertFalse(oldDefault.isDefault());
        assertTrue(selected.isDefault());
        assertTrue(response.isDefault());

        verify(addressRepository).saveAllAndFlush(anyList());
        verify(addressRepository).save(selected);
    }

    @Test
    void shouldPromoteNextAddressWhenDefaultAddressIsDeleted() {

        Address defaultAddress = createAddress(1L, user, true);
        Address remainingAddress = createAddress(2L, user, false);

        when(userRepository.findByEmailForUpdate(user.getEmail()))
                .thenReturn(Optional.of(user));

        when(addressRepository.findByIdAndUserId(1L, 10L))
                .thenReturn(Optional.of(defaultAddress));

        when(addressRepository
                .findAllByUserIdOrderByIsDefaultDescCreatedAtDesc(10L))
                .thenReturn(List.of(remainingAddress));

        addressService.deleteAddress(1L, user.getEmail());

        verify(addressRepository).delete(defaultAddress);
        verify(addressRepository).flush();

        assertTrue(remainingAddress.isDefault());

        verify(addressRepository).save(remainingAddress);
    }

    private AddressRequest createRequest(boolean isDefault) {

        return new AddressRequest(
                "Jibon",
                "01712345678",
                "Road 1",
                "Dhanmondi",
                "Dhaka",
                "Dhaka",
                "Dhaka",
                "1205",
                "Bangladesh",
                isDefault
        );
    }

    private Address createAddress(
            Long id,
            User owner,
            boolean isDefault
    ) {

        Address address = new Address();

        address.setId(id);
        address.setUser(owner);
        address.setFullName("Jibon");
        address.setPhone("01712345678");
        address.setAddressLine("Road 1");
        address.setArea("Dhanmondi");
        address.setCity("Dhaka");
        address.setDistrict("Dhaka");
        address.setCountry("Bangladesh");
        address.setDefault(isDefault);

        return address;
    }
}
