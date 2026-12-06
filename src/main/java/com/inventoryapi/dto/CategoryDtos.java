package com.inventoryapi.dto;

import com.inventoryapi.entity.Category;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class CategoryDtos {
    private CategoryDtos() {}

    @Schema(name = "CategoryCreate")
    public record Create(
            @NotBlank @Size(max = 100) @Schema(example = "Papelaria") String name,
            @Size(max = 500) @Schema(example = "Materiais de escritório") String description) {}

    @Schema(name = "CategoryView")
    public record View(Long id, String name, String description) {
        public static View from(Category category) {
            return new View(category.getId(), category.getName(), category.getDescription());
        }
    }
}
