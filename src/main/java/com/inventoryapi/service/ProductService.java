package com.inventoryapi.service;

import com.inventoryapi.dto.PageResponse;
import com.inventoryapi.dto.ProductDtos;
import com.inventoryapi.entity.Product;
import com.inventoryapi.exception.InventoryException;
import com.inventoryapi.repository.ProductRepository;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductService {
    private static final Set<String> SORT_FIELDS = Set.of(
            "id", "sku", "name", "quantity", "minimumQuantity", "costPrice", "salePrice", "createdAt", "updatedAt");

    private final ProductRepository products;
    private final CategoryService categories;
    private final StockService stock;

    public ProductService(ProductRepository products, CategoryService categories, StockService stock) {
        this.products = products;
        this.categories = categories;
        this.stock = stock;
    }

    @Transactional
    public ProductDtos.View create(ProductDtos.Create request) {
        Instant now = Instant.now();
        Product product = new Product(now);
        product.update(normalizeSku(request.sku()), request.name().strip(), request.description(),
                categories.require(request.categoryId()), request.costPrice(), request.salePrice(),
                request.minimumQuantity(), now);
        products.save(product);
        stock.recordInitialBalance(product, request.initialQuantity(), now);
        return ProductDtos.View.from(product);
    }

    @Transactional
    public ProductDtos.View update(long id, ProductDtos.Update request) {
        Product product = products.findForUpdate(id).orElseThrow(ProductService::missingProduct);
        product.update(normalizeSku(request.sku()), request.name().strip(), request.description(),
                categories.require(request.categoryId()), request.costPrice(), request.salePrice(),
                request.minimumQuantity(), Instant.now());
        return ProductDtos.View.from(product);
    }

    @Transactional
    public void deactivate(long id) {
        products.findForUpdate(id).orElseThrow(ProductService::missingProduct).deactivate(Instant.now());
    }

    public ProductDtos.View get(long id) {
        return ProductDtos.View.from(products.findById(id).orElseThrow(ProductService::missingProduct));
    }

    public PageResponse<ProductDtos.View> list(String name, String sku, Long categoryId,
                                                Boolean active, Pageable page) {
        Specification<Product> filter = Specification.unrestricted();
        if (name != null && !name.isBlank()) {
            String fragment = name.strip().toLowerCase(Locale.ROOT);
            filter = filter.and((root, query, cb) -> cb.gt(cb.locate(cb.lower(root.get("name")), fragment), 0));
        }
        if (sku != null && !sku.isBlank()) {
            filter = filter.and((root, query, cb) -> cb.equal(root.get("sku"), normalizeSku(sku.strip())));
        }
        if (categoryId != null) {
            filter = filter.and((root, query, cb) -> cb.equal(root.get("category").get("id"), categoryId));
        }
        if (active != null) {
            filter = filter.and((root, query, cb) -> cb.equal(root.get("active"), active));
        }
        return PageResponse.from(products.findAll(filter, Paging.validate(page, SORT_FIELDS))
                .map(ProductDtos.View::from));
    }

    public PageResponse<ProductDtos.View> lowStock(Pageable page) {
        return PageResponse.from(products.findLowStock(Paging.validate(page, SORT_FIELDS))
                .map(ProductDtos.View::from));
    }

    public ProductDtos.Summary summary() {
        var totals = products.summarizeActive();
        return new ProductDtos.Summary(totals.getActiveProducts(), totals.getTotalUnits(),
                totals.getLowStockProducts(), totals.getTotalCost(), totals.getTotalSaleValue());
    }

    static InventoryException missingProduct() {
        return new InventoryException(InventoryException.Kind.NOT_FOUND, "product_not_found", "Produto não encontrado.");
    }

    private static String normalizeSku(String sku) {
        return sku.toUpperCase(Locale.ROOT);
    }
}
