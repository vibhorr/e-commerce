package com.bookworm.service;

import com.bookworm.dto.Dtos.AddressDto;
import com.bookworm.dto.Dtos.AddressRequest;
import com.bookworm.entity.Address;
import com.bookworm.exception.ApiException;
import com.bookworm.repository.AddressRepository;
import com.bookworm.repository.OrderRepository;
import com.bookworm.repository.UserRepository;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class AddressService {

    private final AddressRepository addressRepository;
    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final Mapper mapper;

    @Transactional(readOnly = true)
    public List<AddressDto> list(Long userId) {
        return addressRepository.findByUserIdAndSavedTrueOrderById(userId).stream()
                .map(mapper::toDto).collect(Collectors.toList());
    }

    public AddressDto create(Long userId, AddressRequest request) {
        return mapper.toDto(createEntity(userId, request));
    }

    public Address createEntity(Long userId, AddressRequest request) {
        Address address = new Address();
        address.setUser(userRepository.getRequired(userId));
        copy(request, address);
        return addressRepository.save(address);
    }

    public AddressDto update(Long userId, Long addressId, AddressRequest request) {
        Address address = find(userId, addressId);
        copy(request, address);
        return mapper.toDto(address);
    }

    public void delete(Long userId, Long addressId) {
        Address address = find(userId, addressId);
        if (orderRepository.existsByDeliveryAddressId(addressId)) {
            // Past orders keep their delivery address; only hide it from the saved list.
            address.setSaved(false);
        } else {
            addressRepository.delete(address);
        }
    }

    public Address find(Long userId, Long addressId) {
        return addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> ApiException.notFound("Address not found"));
    }

    private void copy(AddressRequest r, Address a) {
        a.setFirstName(r.getFirstName());
        a.setLastName(r.getLastName());
        a.setAddressLine(r.getAddressLine());
        a.setEmail(r.getEmail());
        a.setCity(r.getCity());
        a.setPin(r.getPin());
        a.setPhone(r.getPhone());
        a.setState(r.getState());
        a.setCountry(r.getCountry());
        a.setSaved(r.isSaved());
    }
}
