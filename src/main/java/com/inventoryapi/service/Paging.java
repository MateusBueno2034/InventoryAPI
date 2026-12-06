package com.inventoryapi.service;

import com.inventoryapi.exception.InventoryException;
import java.util.Set;
import org.springframework.data.domain.*;

final class Paging {
    private Paging() {}

    static Pageable validate(Pageable page, Set<String> allowed) {
        for (Sort.Order order : page.getSort()) {
            if (!allowed.contains(order.getProperty())) {
                throw new InventoryException(InventoryException.Kind.INVALID, "invalid_sort",
                        "Campo de ordenação inválido: " + order.getProperty());
            }
        }
        Sort sort = page.getSort();
        if (sort.getOrderFor("id") == null) {
            sort = sort.and(Sort.by("id"));
        }
        return PageRequest.of(page.getPageNumber(), page.getPageSize(), sort);
    }
}
