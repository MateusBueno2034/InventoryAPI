package com.inventoryapi.service;

import com.inventoryapi.dto.MovementDtos;
import com.inventoryapi.dto.PageResponse;
import com.inventoryapi.entity.MovementType;
import com.inventoryapi.entity.Product;
import com.inventoryapi.entity.StockMovement;
import com.inventoryapi.exception.InventoryException;
import com.inventoryapi.repository.ProductRepository;
import com.inventoryapi.repository.StockMovementRepository;
import java.time.Instant;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.inventoryapi.exception.InventoryException.Kind.*;

@Service
@Transactional(readOnly = true)
public class StockService {
    private final ProductRepository products;
    private final StockMovementRepository movements;

    public StockService(ProductRepository products, StockMovementRepository movements) {
        this.products = products;
        this.movements = movements;
    }

    @Transactional
    public MovementDtos.View move(long productId, MovementDtos.Create request) {
        Product product = products.findForUpdate(productId).orElseThrow(ProductService::missingProduct);
        if (!product.isActive()) {
            throw new InventoryException(CONFLICT, "inactive_product", "O produto está inativo.");
        }
        int quantity = request.quantity();
        if (quantity < 0 || (quantity == 0 && request.type() != MovementType.ADJUSTMENT)) {
            throw new InventoryException(INVALID, "invalid_quantity", "Entradas e saídas exigem quantidade positiva.");
        }
        int balance = product.getQuantity();
        long next = switch (request.type()) {
            case ENTRY -> (long) balance + quantity;
            case EXIT -> (long) balance - quantity;
            case ADJUSTMENT -> quantity;
        };
        if (next < 0 || next > Integer.MAX_VALUE) {
            throw new InventoryException(CONFLICT, "stock_out_of_range", "Saldo insuficiente ou acima do limite permitido.");
        }
        return MovementDtos.View.from(record(product, request.type(), quantity, (int) next,
                request.note(), Instant.now()));
    }

    public PageResponse<MovementDtos.View> history(long productId, Pageable page) {
        if (!products.existsById(productId)) {
            throw ProductService.missingProduct();
        }
        return PageResponse.from(movements.findByProductId(productId,
                Paging.validate(page, Set.of("id", "occurredAt", "type", "quantity"))).map(MovementDtos.View::from));
    }

    public MovementDtos.View get(long productId, long movementId) {
        return movements.findById(movementId)
                .filter(movement -> movement.getProduct().getId() == productId)
                .map(MovementDtos.View::from)
                .orElseThrow(() -> new InventoryException(NOT_FOUND, "movement_not_found", "Movimentação não encontrada."));
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void recordInitialBalance(Product product, int quantity, Instant now) {
        record(product, MovementType.ADJUSTMENT, quantity, quantity, "Saldo inicial", now);
    }

    private StockMovement record(Product product, MovementType type, int quantity, int next,
                                 String note, Instant now) {
        var movement = new StockMovement(product, type, quantity, product.getQuantity(), next, note, now);
        product.changeBalance(next, now);
        return movements.save(movement);
    }
}
