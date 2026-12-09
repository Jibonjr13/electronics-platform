
package com.electronics.backend.service;

import com.electronics.backend.dto.AddressRequest;
import com.electronics.backend.dto.AddressResponse;
import com.electronics.backend.dto.AddressUpdateRequest;
import com.electronics.backend.entity.Address;
import com.electronics.backend.entity.User;
import com.electronics.backend.mapper.AddressMapper;
import com.electronics.backend.repository.AddressRepository;
import com.electronics.backend.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class AddressService {

    private final AddressRepository addressRepository;
    private final UserRepository userRepository;
    private final AddressMapper addressMapper;

    public AddressService(
            AddressRepository addressRepository,
            UserRepository userRepository,
            AddressMapper addressMapper) {

        this.addressRepository = addressRepository;
        this.userRepository = userRepository;
        this.addressMapper = addressMapper;
    }

    // Get All Addresses
    @Transactional(readOnly = true)
    public List<AddressResponse> getAddresses(String email) {

        User user = getUser(email);

        return addressRepository
            .findAllByUserIdOrderByIsDefaultDescCreatedAtDesc(user.getId())
            .stream()
            .map(addressMapper::toResponse)
            .toList();
    }

    // Create Address
    @Transactional
    public AddressResponse createAddress(
            AddressRequest request,
            String email) {

        User user = getUserForUpdate(email);


        List<Address> addresses =
            addressRepository
                .findAllByUserIdOrderByIsDefaultDescCreatedAtDesc(
                    user.getId()
                );

        boolean makeDefault =
            request.isDefault() || addresses.isEmpty();

        if (makeDefault) {
            clearDefaultAddress(addresses);
        }

        Address address = addressMapper.toEntity(request, user);
        address.setDefault(makeDefault);

        return addressMapper.toResponse(
            addressRepository.save(address)
        );
    }

    // Update Address
    @Transactional
    public AddressResponse updateAddress(
            Long id,
            AddressRequest request,
            String email) {

        User user = getUserForUpdate(email);
        Address address = getAddress(id, user.getId());

        List<Address> addresses =
            addressRepository
                .findAllByUserIdOrderByIsDefaultDescCreatedAtDesc(
                    user.getId()
                );

        if (request.isDefault()) {
            clearDefaultAddress(addresses);
        }

        addressMapper.updateEntity(address, request);

        return addressMapper.toResponse(
            addressRepository.save(address)
        );
    }

    // Set Default Address
    @Transactional
    public AddressResponse setDefaultAddress(
            Long id,
            String email) {

        User user = getUserForUpdate(email);
        Address address = getAddress(id, user.getId());

        List<Address> addresses =
            addressRepository
                .findAllByUserIdOrderByIsDefaultDescCreatedAtDesc(
                    user.getId()
                );

        clearDefaultAddress(addresses);

        address.setDefault(true);

        return addressMapper.toResponse(
            addressRepository.save(address)
        );
    }

    // Delete Address
    @Transactional
    public void deleteAddress(Long id, String email) {

        User user = getUserForUpdate(email);
        Address address = getAddress(id, user.getId());

        boolean wasDefault = address.isDefault();

        addressRepository.delete(address);
        addressRepository.flush();

        if (wasDefault) {

            List<Address> remaining =
                addressRepository
                    .findAllByUserIdOrderByIsDefaultDescCreatedAtDesc(
                        user.getId()
                    );

            if (!remaining.isEmpty()) {
                Address nextDefault = remaining.get(0);
                nextDefault.setDefault(true);
                addressRepository.save(nextDefault);
            }
        }
    }

    // Clear Existing Default Address
    private void clearDefaultAddress(List<Address> addresses) {

        boolean changed = false;

        for (Address address : addresses) {
            if (address.isDefault()) {
                address.setDefault(false);
                changed = true;
            }
        }

        if (changed) {
            addressRepository.saveAllAndFlush(addresses);
        }
    }

    // Find User
    private User getUser(String email) {

        return userRepository.findByEmail(email)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "User not found"
            ));
    }

    // Find User With Database Lock
    private User getUserForUpdate(String email) {

        return userRepository.findByEmailForUpdate(email)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "User not found"
            ));
    }

    // Find Address Belonging To User
    private Address getAddress(Long id, Long userId) {

        return addressRepository.findByIdAndUserId(id, userId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Address not found"
            ));
    }




    // Partial Update Address
    @Transactional
    public AddressResponse patchAddress(
            Long id,
            AddressUpdateRequest request,
            String email) {

        User user = getUserForUpdate(email);

        Address address = getAddress(id, user.getId());

        addressMapper.patchEntity(address, request);

        return addressMapper.toResponse(
            addressRepository.save(address)
        );
    }
}
