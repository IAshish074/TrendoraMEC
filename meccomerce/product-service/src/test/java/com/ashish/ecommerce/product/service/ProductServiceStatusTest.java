package com.ashish.ecommerce.product.service;

import com.ashish.ecommerce.common.exception.ApiException;
import com.ashish.ecommerce.product.dto.ProductResponse;
import com.ashish.ecommerce.product.dto.UpdateProductRequest;
import com.ashish.ecommerce.product.dto.UpdateProductStatusRequest;
import com.ashish.ecommerce.product.entity.Category;
import com.ashish.ecommerce.product.entity.Product;
import com.ashish.ecommerce.product.repository.CategoryRepository;
import com.ashish.ecommerce.product.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceStatusTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private ProductService productService;

    @Test
    void updateProductStatusTogglesIsActive() {
        Product product = Product.builder()
                .id(5L)
                .sku("TR-005")
                .name("Classic Jacket")
                .price(new BigDecimal("49.99"))
                .isActive(true)
                .build();

        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductResponse updated = productService.updateProductStatus(
                5L,
                UpdateProductStatusRequest.builder().isActive(false).build()
        );

        assertFalse(updated.isActive());

        ProductResponse reactivated = productService.updateProductStatus(
                5L,
                UpdateProductStatusRequest.builder().status("ACTIVE").build()
        );

        assertTrue(reactivated.isActive());
    }

    @Test
    void updateProductStatusRejectsInvalidStringStatus() {
        Product product = Product.builder()
                .id(5L)
                .sku("TR-005")
                .name("Classic Jacket")
                .price(new BigDecimal("49.99"))
                .isActive(true)
                .build();

        when(productRepository.findById(5L)).thenReturn(Optional.of(product));

        ApiException ex = assertThrows(ApiException.class, () ->
                productService.updateProductStatus(5L, UpdateProductStatusRequest.builder().status("ARCHIVED_INVALID").build())
        );
        assertEquals(400, ex.getStatusCode());
    }

    @Test
    void updateProductResolvesCategoryByNameAndUpdatesStatus() {
        Product product = Product.builder()
                .id(8L)
                .sku("TR-008")
                .name("Denim Shirt")
                .price(new BigDecimal("39.99"))
                .isActive(true)
                .build();
        Category category = Category.builder().id(3L).name("Top Wear").slug("top-wear").build();

        when(productRepository.findById(8L)).thenReturn(Optional.of(product));
        when(categoryRepository.findByNameIgnoreCase("Top Wear")).thenReturn(Optional.of(category));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductResponse updated = productService.updateProduct(
                8L,
                UpdateProductRequest.builder().category("Top Wear").isActive(false).build()
        );

        assertFalse(updated.isActive());
        assertEquals("Top Wear", updated.getCategoryName());
        assertEquals(3L, updated.getCategoryId());
    }
}

