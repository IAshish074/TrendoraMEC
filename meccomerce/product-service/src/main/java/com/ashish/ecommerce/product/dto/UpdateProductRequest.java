package com.ashish.ecommerce.product.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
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
public class UpdateProductRequest {
    private String sku;
    private String name;
    private String description;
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
    private Boolean isFeatured;
    @JsonAlias({"active", "isActive"})
    private Boolean isActive;
    private String status;
    private List<String> imageUrls;
}
