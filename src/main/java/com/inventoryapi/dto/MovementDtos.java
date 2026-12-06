package com.inventoryapi.dto;

import com.inventoryapi.entity.MovementType;
import com.inventoryapi.entity.StockMovement;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import java.time.Instant;

public final class MovementDtos {
    private MovementDtos() {}

    @Schema(name = "MovementCreate")
    public record Create(
            @NotNull @Schema(example = "ENTRY") MovementType type,
            @NotNull @PositiveOrZero
            @Schema(example = "5", description = "Unidades em ENTRY/EXIT, saldo final em ADJUSTMENT")
            Integer quantity,
            @Size(max = 500) @Schema(example = "Reposição do estoque") String note) {}

    @Schema(name = "MovementView")
    public record View(Long id, Long productId, MovementType type, int quantity,
                       int previousBalance, int newBalance, String note, Instant occurredAt) {
        public static View from(StockMovement movement) {
            return new View(movement.getId(), movement.getProduct().getId(), movement.getType(),
                    movement.getQuantity(), movement.getPreviousBalance(), movement.getNewBalance(),
                    movement.getNote(), movement.getOccurredAt());
        }
    }
}
