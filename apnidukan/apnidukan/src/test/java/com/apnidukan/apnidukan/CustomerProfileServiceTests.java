package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.dto.request.CustomerAddressRequest;
import com.apnidukan.apnidukan.dto.request.CustomerProfileUpdateRequest;
import com.apnidukan.apnidukan.entity.CustomerAddress;
import com.apnidukan.apnidukan.entity.CustomerProfile;
import com.apnidukan.apnidukan.entity.Role;
import com.apnidukan.apnidukan.entity.User;
import com.apnidukan.apnidukan.enums.CustomerAddressType;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.CustomerAddressRepository;
import com.apnidukan.apnidukan.repository.CustomerProfileRepository;
import com.apnidukan.apnidukan.repository.UserRepository;
import com.apnidukan.apnidukan.service.CustomerProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerProfileServiceTests {
    private static final long USER_ID = 52L;
    private static final long PROFILE_ID = 71L;

    @Mock private CustomerProfileRepository profileRepository;
    @Mock private CustomerAddressRepository addressRepository;
    @Mock private UserRepository userRepository;

    private CustomerProfileService service;
    private CustomerProfile profile;
    private User user;

    @BeforeEach
    void setUp() {
        service = new CustomerProfileService(profileRepository, addressRepository, userRepository);
        user = user(USER_ID, "customer@example.com", "CUSTOMER");
        profile = new CustomerProfile();
        profile.setId(PROFILE_ID);
        profile.setUser(user);
    }

    @Test
    void retrievesSafeCustomerProfileAndUpdatesOnlyPermittedUserFields() {
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(profile));
        var response = service.getProfile(USER_ID);
        assertThat(response.id()).isEqualTo(PROFILE_ID);
        assertThat(response.user().email()).isEqualTo(user.getEmail());
        assertThat(response.user().roles()).containsExactly("CUSTOMER");

        when(profileRepository.findLockedByUserId(USER_ID)).thenReturn(Optional.of(profile));
        when(userRepository.existsByMobileNumber("+919876543212")).thenReturn(false);
        var updated = service.updateProfile(USER_ID,
                new CustomerProfileUpdateRequest("New Customer", "+919876543212"));
        assertThat(updated.user().fullName()).isEqualTo("New Customer");
        assertThat(updated.user().mobileNumber()).isEqualTo("+919876543212");
        assertThat(user.isMobileVerified()).isFalse();
    }

    @Test
    void createsFirstAddressAsDefaultAndReturnsAddressDto() {
        when(profileRepository.findLockedByUserId(USER_ID)).thenReturn(Optional.of(profile));
        when(addressRepository.findAllByCustomer_IdOrderByIdAsc(PROFILE_ID)).thenReturn(new ArrayList<>());
        when(addressRepository.save(any(CustomerAddress.class))).thenAnswer(invocation -> {
            CustomerAddress address = invocation.getArgument(0);
            address.setId(100L);
            return address;
        });

        var response = service.createAddress(USER_ID, addressRequest(true, "452001"));
        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.addressType()).isEqualTo(CustomerAddressType.HOME);
        assertThat(response.isDefault()).isTrue();
        ArgumentCaptor<CustomerAddress> captor = ArgumentCaptor.forClass(CustomerAddress.class);
        verify(addressRepository).save(captor.capture());
        assertThat(captor.getValue().getCustomer()).isSameAs(profile);
        assertThat(captor.getValue().getLatitude()).isEqualByComparingTo("22.7196");
    }

    @Test
    void listsOnlyOwnedAddressesAndRejectsCrossCustomerReadOrUpdate() {
        CustomerAddress own = address(10L, true);
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(profile));
        when(addressRepository.findAllByCustomer_IdOrderByIdAsc(PROFILE_ID)).thenReturn(List.of(own));
        assertThat(service.listAddresses(USER_ID)).extracting("id").containsExactly(10L);

        when(addressRepository.findByIdAndCustomer_Id(999L, PROFILE_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getAddress(USER_ID, 999L))
                .isInstanceOf(ApiException.class);
        when(profileRepository.findLockedByUserId(USER_ID)).thenReturn(Optional.of(profile));
        assertThatThrownBy(() -> service.updateAddress(USER_ID, 999L, addressRequest(false, "452001")))
                .isInstanceOf(ApiException.class);
        verify(addressRepository, never()).save(any());
    }

    @Test
    void switchingDefaultUnsetsOtherAddressAndDeletePromotesNextAddress() {
        CustomerAddress first = address(10L, true);
        CustomerAddress second = address(11L, false);
        when(profileRepository.findLockedByUserId(USER_ID)).thenReturn(Optional.of(profile));
        when(addressRepository.findByIdAndCustomer_Id(11L, PROFILE_ID)).thenReturn(Optional.of(second));
        when(addressRepository.findAllByCustomer_IdOrderByIdAsc(PROFILE_ID))
                .thenReturn(List.of(first, second));

        var response = service.markDefault(USER_ID, 11L);
        assertThat(response.isDefault()).isTrue();
        assertThat(first.isDefaultAddress()).isFalse();
        assertThat(second.isDefaultAddress()).isTrue();

        when(addressRepository.findByIdAndCustomer_Id(11L, PROFILE_ID)).thenReturn(Optional.of(second));
        when(addressRepository.findFirstByCustomer_IdAndIdNotOrderByIdAsc(PROFILE_ID, 11L))
                .thenReturn(Optional.of(first));
        service.deleteAddress(USER_ID, 11L);
        verify(addressRepository).delete(second);
        assertThat(first.isDefaultAddress()).isTrue();
    }

    @Test
    void updatingAddressAndDeletingNonDefaultDoNotChangeDefaultSelection() {
        CustomerAddress current = address(10L, true);
        CustomerAddress other = address(11L, false);
        when(profileRepository.findLockedByUserId(USER_ID)).thenReturn(Optional.of(profile));
        when(addressRepository.findByIdAndCustomer_Id(11L, PROFILE_ID)).thenReturn(Optional.of(other));
        when(addressRepository.findAllByCustomer_IdOrderByIdAsc(PROFILE_ID)).thenReturn(List.of(current, other));

        var response = service.updateAddress(USER_ID, 11L, addressRequest(false, "452002"));
        assertThat(response.pincode()).isEqualTo("452002");
        assertThat(current.isDefaultAddress()).isTrue();
        assertThat(other.isDefaultAddress()).isFalse();

        service.deleteAddress(USER_ID, 11L);
        verify(addressRepository, never()).findFirstByCustomer_IdAndIdNotOrderByIdAsc(PROFILE_ID, 11L);
    }

    @Test
    void missingProfileReturnsNotFound() {
        when(profileRepository.findByUser_Id(USER_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getProfile(USER_ID))
                .isInstanceOf(ApiException.class)
                .hasMessage("Customer profile not found");
    }

    private CustomerAddressRequest addressRequest(boolean isDefault, String pincode) {
        return new CustomerAddressRequest(CustomerAddressType.HOME, "12", "Main Road", "Vijay Nagar",
                "Near Park", "Indore", "Madhya Pradesh", pincode, new BigDecimal("22.7196000"),
                new BigDecimal("75.8577000"), isDefault);
    }

    private CustomerAddress address(Long id, boolean isDefault) {
        CustomerAddress address = new CustomerAddress();
        address.setId(id);
        address.setCustomer(profile);
        address.setAddressType("HOME");
        address.setArea("Area");
        address.setCity("Indore");
        address.setState("Madhya Pradesh");
        address.setPincode("452001");
        address.setDefaultAddress(isDefault);
        return address;
    }

    static User user(Long id, String email, String roleName) {
        Role role = new Role();
        role.setRoleName(roleName);
        User user = new User();
        user.setId(id);
        user.setFullName("Test Person");
        user.setEmail(email);
        user.setMobileNumber("+919876543210");
        user.setAccountStatus("ACTIVE");
        user.setEmailVerified(true);
        user.setRoles(new HashSet<>(Set.of(role)));
        return user;
    }
}
