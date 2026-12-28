package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.controller.ProductCategoryController;
import com.apnidukan.apnidukan.controller.ShopkeeperInventoryController;
import com.apnidukan.apnidukan.controller.ShopkeeperProductController;
import com.apnidukan.apnidukan.dto.request.ProductRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ProductAccessValidationTests {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void productManagementRequiresShopkeeperAndCategoryMutationRequiresAdmin() throws Exception {
        assertThat(ShopkeeperProductController.class.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("hasRole('SHOPKEEPER')");
        assertThat(ShopkeeperInventoryController.class.getAnnotation(PreAuthorize.class).value())
                .isEqualTo("hasRole('SHOPKEEPER')");
        assertThat(ProductCategoryController.class.getMethod("create",
                com.apnidukan.apnidukan.dto.request.ProductCategoryCreateRequest.class)
                .getAnnotation(PreAuthorize.class).value()).isEqualTo("hasRole('ADMIN')");
    }

    @Test
    void productValidationRejectsNegativePricesAndStock() {
        ProductRequest invalid = new ProductRequest("Milk", null, null, "SKU", null,
                1L, new BigDecimal("-1"), new BigDecimal("-2"), "unit",
                "ACTIVE", -1, -2);

        assertThat(validator.validate(invalid)).hasSize(4);
    }
}
