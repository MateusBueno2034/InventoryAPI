package com.inventoryapi.repository;

import com.inventoryapi.entity.Product;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findForUpdate(long id);

    @Query("select p from Product p where p.active = true and p.quantity <= p.minimumQuantity")
    Page<Product> findLowStock(Pageable pageable);

    @Query(value = """
            SELECT count(*) AS "activeProducts",
                   coalesce(sum(quantity), 0) AS "totalUnits",
                   count(*) FILTER (WHERE quantity <= minimum_quantity) AS "lowStockProducts",
                   coalesce(sum(quantity * cost_price), 0.00) AS "totalCost",
                   coalesce(sum(quantity * sale_price), 0.00) AS "totalSaleValue"
            FROM products WHERE active
            """, nativeQuery = true)
    Totals summarizeActive();

    interface Totals {
        long getActiveProducts();
        long getTotalUnits();
        long getLowStockProducts();
        BigDecimal getTotalCost();
        BigDecimal getTotalSaleValue();
    }
}
