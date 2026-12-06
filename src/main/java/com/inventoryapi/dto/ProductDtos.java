package com.inventoryapi.dto;

import com.inventoryapi.entity.Product;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;

public final class ProductDtos {
    private ProductDtos() {}

    @Schema(name = "ProductCreate")
    public record Create(
            @NotBlank @Size(max = 64) @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._-]*")
            @Schema(example = "CAD-A5") String sku,
            @NotBlank @Size(max = 120) @Schema(example = "Caderno A5") String name,
            @Size(max = 500) @Schema(example = "Capa azul") String description,
            @NotNull @Positive @Schema(example = "1") Long categoryId,
            @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 2)
            @Schema(example = "9.50") BigDecimal costPrice,
            @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 2)
            @Schema(example = "18.90") BigDecimal salePrice,
            @NotNull @PositiveOrZero @Schema(example = "10") Integer minimumQuantity,
            @NotNull @PositiveOrZero @Schema(example = "40") Integer initialQuantity) {}

    @Schema(name = "ProductUpdate")
    public record Update(
            @NotBlank @Size(max = 64) @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._-]*")
            @Schema(example = "CAD-A5") String sku,
            @NotBlank @Size(max = 120) @Schema(example = "Caderno A5") String name,
            @Size(max = 500) @Schema(example = "Capa azul") String description,
            @NotNull @Positive @Schema(example = "1") Long categoryId,
            @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 2)
            @Schema(example = "9.50") BigDecimal costPrice,
            @NotNull @DecimalMin("0.00") @Digits(integer = 12, fraction = 2)
            @Schema(example = "18.90") BigDecimal salePrice,
            @NotNull @PositiveOrZero @Schema(example = "10") Integer minimumQuantity) {}

    @Schema(name = "ProductView")
    public record View(Long id, String sku, String name, String description, Long categoryId,
                       BigDecimal costPrice, BigDecimal salePrice, int quantity, int minimumQuantity,
                       boolean active, Instant createdAt, Instant updatedAt) {
        public static View from(Product product) {
            return new View(product.getId(), product.getSku(), product.getName(), product.getDescription(),
                    product.getCategory().getId(), product.getCostPrice(), product.getSalePrice(),
                    product.getQuantity(), product.getMinimumQuantity(), product.isActive(),
                    product.getCreatedAt(), product.getUpdatedAt());
        }
    }

    @Schema(name = "StockSummary")
    public record Summary(long activeProducts, long totalUnits, long lowStockProducts,
                          BigDecimal totalCost, BigDecimal totalSaleValue) {}
}
