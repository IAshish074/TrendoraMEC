package com.ashish.ecommerce.product.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateProductRequest {

    @NotBlank(message = "Product SKU is required")
    private String sku;

    @NotBlank(message = "Product name is required")
    private String name;

    private String description;

    @NotNull(message = "Price is required")
    @Positive(message = "Price must be positive")
    private BigDecimal price;

    private BigDecimal originalPrice;

    private String brand;

    private String material;

    private Long categoryId;

    private String category;

    private String gender;

    private List<String> sizes;

    private List<String> colors;

    @JsonAlias({"featured", "isFeatured"})
    private boolean isFeatured;

    @JsonAlias({"active", "isActive"})
    private Boolean isActive;

    private List<String> imageUrls;
}
