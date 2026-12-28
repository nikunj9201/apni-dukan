package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.controller.CustomerController;
import com.apnidukan.apnidukan.controller.ShopkeeperController;
import com.apnidukan.apnidukan.dto.request.CustomerAddressRequest;
import com.apnidukan.apnidukan.dto.request.CustomerProfileUpdateRequest;
import com.apnidukan.apnidukan.dto.request.ShopkeeperProfileUpdateRequest;
import com.apnidukan.apnidukan.enums.CustomerAddressType;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ProfileAccessAndValidationTests {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void profileControllersRequireTheCorrectRoles() {
        assertThat(CustomerController.class.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("hasRole('CUSTOMER')");
        assertThat(ShopkeeperController.class.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("hasRole('SHOPKEEPER')");
    }

    @Test
    void addressValidationRejectsInvalidPincodeAndCoordinates() {
        CustomerAddressRequest invalid = new CustomerAddressRequest(CustomerAddressType.HOME,
                null, null, "Area", null, "Indore", "Madhya Pradesh", "01234",
                new BigDecimal("91"), new BigDecimal("181"), false);
        assertThat(validator.validate(invalid)).hasSize(3);
    }

    @Test
    void profileUpdatesCannotCarryRolesOrAccountStatuses() {
        assertThat(CustomerProfileUpdateRequest.class.getRecordComponents())
                .extracting("name").containsExactly("fullName", "mobileNumber");
        assertThat(ShopkeeperProfileUpdateRequest.class.getRecordComponents())
                .extracting("name").containsExactly("businessName", "fullName", "mobileNumber");
    }
}
