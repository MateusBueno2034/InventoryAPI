package com.inventoryapi.service;

import com.inventoryapi.dto.CategoryDtos;
import com.inventoryapi.dto.PageResponse;
import com.inventoryapi.entity.Category;
import com.inventoryapi.exception.InventoryException;
import com.inventoryapi.repository.CategoryRepository;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CategoryService {
    private final CategoryRepository categories;

    public CategoryService(CategoryRepository categories) {
        this.categories = categories;
    }

    @Transactional
    public CategoryDtos.View create(CategoryDtos.Create request) {
        return CategoryDtos.View.from(categories.save(new Category(request.name().strip(), request.description())));
    }

    public CategoryDtos.View get(long id) {
        return CategoryDtos.View.from(require(id));
    }

    public PageResponse<CategoryDtos.View> list(Pageable page) {
        return PageResponse.from(categories.findAll(Paging.validate(page, Set.of("id", "name")))
                .map(CategoryDtos.View::from));
    }

    Category require(long id) {
        return categories.findById(id).orElseThrow(() -> new InventoryException(
                InventoryException.Kind.NOT_FOUND, "category_not_found", "Categoria não encontrada."));
    }
}
