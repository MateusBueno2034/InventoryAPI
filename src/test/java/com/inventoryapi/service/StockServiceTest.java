package com.inventoryapi.service;

import com.inventoryapi.dto.MovementDtos;
import com.inventoryapi.entity.*;
import com.inventoryapi.exception.InventoryException;
import com.inventoryapi.repository.ProductRepository;
import com.inventoryapi.repository.StockMovementRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StockServiceTest {
    @Mock ProductRepository products;
    @Mock StockMovementRepository movements;
    StockService stock;
    Product product;

    @BeforeEach
    void setUp() {
        stock = new StockService(products, movements);
        product = new Product(Instant.now());
        product.changeBalance(5, Instant.now());
        when(products.findForUpdate(1)).thenReturn(Optional.of(product));
    }

    @Test
    void entryExitAndAdjustmentPreserveBalances() {
        when(movements.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var entry = stock.move(1, new MovementDtos.Create(MovementType.ENTRY, 3, "Reposição"));
        var exit = stock.move(1, new MovementDtos.Create(MovementType.EXIT, 2, null));
        var adjustment = stock.move(1, new MovementDtos.Create(MovementType.ADJUSTMENT, 0, "Contagem"));

        assertThat(entry.previousBalance()).isEqualTo(5);
        assertThat(entry.newBalance()).isEqualTo(8);
        assertThat(exit.previousBalance()).isEqualTo(8);
        assertThat(exit.newBalance()).isEqualTo(6);
        assertThat(adjustment.previousBalance()).isEqualTo(6);
        assertThat(adjustment.newBalance()).isZero();
        assertThat(product.getQuantity()).isZero();
    }

    @Test
    void rejectsInsufficientBalanceWithoutWritingHistory() {
        assertThatThrownBy(() -> stock.move(1, new MovementDtos.Create(MovementType.EXIT, 6, null)))
                .isInstanceOf(InventoryException.class)
                .extracting("code").isEqualTo("stock_out_of_range");
        assertThat(product.getQuantity()).isEqualTo(5);
        verifyNoInteractions(movements);
    }

    @Test
    void rejectsOverflowWithoutWritingHistory() {
        assertThatThrownBy(() -> stock.move(1, new MovementDtos.Create(MovementType.ENTRY, Integer.MAX_VALUE, null)))
                .isInstanceOf(InventoryException.class);
        assertThat(product.getQuantity()).isEqualTo(5);
        verifyNoInteractions(movements);
    }

    @Test
    void rejectsZeroExit() {
        assertThatThrownBy(() -> stock.move(1, new MovementDtos.Create(MovementType.EXIT, 0, null)))
                .isInstanceOf(InventoryException.class)
                .extracting("code").isEqualTo("invalid_quantity");
        verifyNoInteractions(movements);
    }
}
