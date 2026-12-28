package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.dto.request.ProductCategoryCreateRequest;
import com.apnidukan.apnidukan.dto.request.ProductCategoryUpdateRequest;
import com.apnidukan.apnidukan.entity.ProductCategory;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.ProductCategoryRepository;
import com.apnidukan.apnidukan.service.ProductCategoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductCategoryServiceTests {
    @Mock private ProductCategoryRepository repository;
    private ProductCategoryService service;

    @BeforeEach
    void setUp() {
        service = new ProductCategoryService(repository);
    }

    @Test
    void createsTopLevelCategoryAsActiveWithTrimmedName() {
        when(repository.findByParentCategoryIsNullAndNameIgnoreCase("Dairy")).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(ProductCategory.class))).thenAnswer(invocation -> {
            ProductCategory category = invocation.getArgument(0);
            category.setId(4L);
            return category;
        });

        var response = service.create(new ProductCategoryCreateRequest(" Dairy ", "Milk and cheese"));

        assertThat(response.categoryId()).isEqualTo(4L);
        assertThat(response.name()).isEqualTo("Dairy");
        assertThat(response.active()).isTrue();
    }

    @Test
    void rejectsDuplicateTopLevelCategoryName() {
        ProductCategory existing = new ProductCategory();
        when(repository.findByParentCategoryIsNullAndNameIgnoreCase("Dairy"))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.create(new ProductCategoryCreateRequest("Dairy", null)))
                .isInstanceOf(ApiException.class)
                .hasMessage("A top-level product category with that name already exists");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void deactivatesCategoryWithoutDeletingReferencedRecord() {
        ProductCategory category = new ProductCategory();
        category.setId(4L);
        category.setName("Dairy");
        category.setActive(true);
        when(repository.findById(4L)).thenReturn(Optional.of(category));

        var response = service.setActive(4L, false);

        assertThat(response.active()).isFalse();
        assertThat(category.getId()).isEqualTo(4L);
        verify(repository, never()).delete(any());
    }

    @Test
    void updatePreservesExistingActiveFlag() {
        ProductCategory category = new ProductCategory();
        category.setId(4L);
        category.setActive(false);
        when(repository.findById(4L)).thenReturn(Optional.of(category));
        when(repository.existsByParentCategoryIsNullAndNameIgnoreCaseAndIdNot("Cold Drinks", 4L))
                .thenReturn(false);
        when(repository.saveAndFlush(category)).thenReturn(category);

        var response = service.update(4L, new ProductCategoryUpdateRequest("Cold Drinks", null));

        assertThat(response.name()).isEqualTo("Cold Drinks");
        assertThat(response.active()).isFalse();
    }
}
