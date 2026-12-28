package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.request.CustomerAddressRequest;
import com.apnidukan.apnidukan.dto.request.CustomerProfileUpdateRequest;
import com.apnidukan.apnidukan.dto.response.CustomerAddressResponse;
import com.apnidukan.apnidukan.dto.response.CustomerProfileResponse;
import com.apnidukan.apnidukan.dto.response.UserResponse;
import com.apnidukan.apnidukan.entity.CustomerAddress;
import com.apnidukan.apnidukan.entity.CustomerProfile;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.enums.CustomerAddressType;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.CustomerAddressRepository;
import com.apnidukan.apnidukan.repository.CustomerProfileRepository;
import com.apnidukan.apnidukan.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CustomerProfileService {
    private final CustomerProfileRepository profileRepository;
    private final CustomerAddressRepository addressRepository;
    private final UserRepository userRepository;

    public CustomerProfileService(CustomerProfileRepository profileRepository,
                                  CustomerAddressRepository addressRepository,
                                  UserRepository userRepository) {
        this.profileRepository = profileRepository;
        this.addressRepository = addressRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public CustomerProfileResponse getProfile(Long authenticatedUserId) {
        CustomerProfile profile = getProfileEntity(authenticatedUserId);
        return toProfileResponse(profile);
    }

    @Transactional
    public CustomerProfileResponse updateProfile(Long authenticatedUserId, CustomerProfileUpdateRequest request) {
        CustomerProfile profile = profileRepository.findLockedByUserId(authenticatedUserId)
                .orElseThrow(this::profileNotFound);
        User user = profile.getUser();
        if (request.fullName() != null) {
            if (request.fullName().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PROFILE", "Full name cannot be blank");
            }
            user.setFullName(request.fullName().trim());
        }
        if (request.mobileNumber() != null && !request.mobileNumber().equals(user.getMobileNumber())) {
            if (userRepository.existsByMobileNumber(request.mobileNumber())) {
                throw new ApiException(HttpStatus.CONFLICT, "MOBILE_ALREADY_REGISTERED",
                        "Mobile number is already registered");
            }
            user.setMobileNumber(request.mobileNumber());
            user.setMobileVerified(false);
        }
        return toProfileResponse(profile);
    }

    @Transactional
    public CustomerAddressResponse createAddress(Long authenticatedUserId, CustomerAddressRequest request) {
        CustomerProfile profile = profileRepository.findLockedByUserId(authenticatedUserId)
                .orElseThrow(this::profileNotFound);
        List<CustomerAddress> addresses = addressRepository.findAllByCustomer_IdOrderByIdAsc(profile.getId());
        CustomerAddress address = new CustomerAddress();
        address.setCustomer(profile);
        applyRequest(address, request);
        boolean makeDefault = request.isDefault() || addresses.isEmpty();
        if (makeDefault) {
            addresses.forEach(existing -> existing.setDefaultAddress(false));
            address.setDefaultAddress(true);
        } else {
            address.setDefaultAddress(false);
        }
        addressRepository.save(address);
        return toAddressResponse(address);
    }

    @Transactional(readOnly = true)
    public List<CustomerAddressResponse> listAddresses(Long authenticatedUserId) {
        CustomerProfile profile = getProfileEntity(authenticatedUserId);
        return addressRepository.findAllByCustomer_IdOrderByIdAsc(profile.getId()).stream()
                .map(this::toAddressResponse).toList();
    }

    @Transactional(readOnly = true)
    public CustomerAddressResponse getAddress(Long authenticatedUserId, Long addressId) {
        CustomerProfile profile = getProfileEntity(authenticatedUserId);
        return toAddressResponse(findOwnedAddress(addressId, profile.getId()));
    }

    @Transactional
    public CustomerAddressResponse updateAddress(Long authenticatedUserId, Long addressId,
                                                  CustomerAddressRequest request) {
        CustomerProfile profile = profileRepository.findLockedByUserId(authenticatedUserId)
                .orElseThrow(this::profileNotFound);
        CustomerAddress address = findOwnedAddress(addressId, profile.getId());
        List<CustomerAddress> addresses = addressRepository.findAllByCustomer_IdOrderByIdAsc(profile.getId());
        applyRequest(address, request);
        if (request.isDefault()) {
            addresses.forEach(existing -> existing.setDefaultAddress(false));
            address.setDefaultAddress(true);
        } else {
            address.setDefaultAddress(false);
        }
        return toAddressResponse(address);
    }

    @Transactional
    public void deleteAddress(Long authenticatedUserId, Long addressId) {
        CustomerProfile profile = profileRepository.findLockedByUserId(authenticatedUserId)
                .orElseThrow(this::profileNotFound);
        CustomerAddress address = findOwnedAddress(addressId, profile.getId());
        boolean wasDefault = address.isDefaultAddress();
        addressRepository.delete(address);
        if (wasDefault) {
            addressRepository.findFirstByCustomer_IdAndIdNotOrderByIdAsc(profile.getId(), addressId)
                    .ifPresent(remaining -> remaining.setDefaultAddress(true));
        }
    }

    @Transactional
    public CustomerAddressResponse markDefault(Long authenticatedUserId, Long addressId) {
        CustomerProfile profile = profileRepository.findLockedByUserId(authenticatedUserId)
                .orElseThrow(this::profileNotFound);
        CustomerAddress address = findOwnedAddress(addressId, profile.getId());
        addressRepository.findAllByCustomer_IdOrderByIdAsc(profile.getId())
                .forEach(existing -> existing.setDefaultAddress(existing.getId().equals(addressId)));
        return toAddressResponse(address);
    }

    private CustomerProfile getProfileEntity(Long authenticatedUserId) {
        return profileRepository.findByUser_Id(authenticatedUserId).orElseThrow(this::profileNotFound);
    }

    private CustomerAddress findOwnedAddress(Long addressId, Long customerId) {
        return addressRepository.findByIdAndCustomer_Id(addressId, customerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ADDRESS_NOT_FOUND",
                        "Customer address not found"));
    }

    private void applyRequest(CustomerAddress address, CustomerAddressRequest request) {
        address.setAddressType(request.addressType().name());
        address.setHouseNumber(normalizeNullable(request.houseNumber()));
        address.setStreet(normalizeNullable(request.street()));
        address.setArea(request.area().trim());
        address.setLandmark(normalizeNullable(request.landmark()));
        address.setCity(request.city().trim());
        address.setState(request.state().trim());
        address.setPincode(request.pincode().trim());
        address.setLatitude(request.latitude());
        address.setLongitude(request.longitude());
    }

    private String normalizeNullable(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private CustomerProfileResponse toProfileResponse(CustomerProfile profile) {
        return new CustomerProfileResponse(profile.getId(), toUserResponse(profile.getUser()));
    }

    private UserResponse toUserResponse(User user) {
        Set<String> roles = user.getRoles().stream().map(role -> role.getRoleName())
                .collect(Collectors.toUnmodifiableSet());
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getMobileNumber(),
                user.isEmailVerified(), user.isMobileVerified(), user.getAccountStatus(), roles);
    }

    private CustomerAddressResponse toAddressResponse(CustomerAddress address) {
        return new CustomerAddressResponse(address.getId(), CustomerAddressType.valueOf(address.getAddressType()),
                address.getHouseNumber(), address.getStreet(), address.getArea(), address.getLandmark(),
                address.getCity(), address.getState(), address.getPincode(), address.getLatitude(),
                address.getLongitude(), address.isDefaultAddress());
    }

    private ApiException profileNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "CUSTOMER_PROFILE_NOT_FOUND",
                "Customer profile not found");
    }
}
