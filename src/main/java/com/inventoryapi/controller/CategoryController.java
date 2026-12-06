package com.inventoryapi.controller;

import com.inventoryapi.dto.CategoryDtos;
import com.inventoryapi.dto.PageResponse;
import com.inventoryapi.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import com.inventoryapi.dto.ApiProblem;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/categories", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Categorias")
public class CategoryController {
    private final CategoryService categories;

    public CategoryController(CategoryService categories) {
        this.categories = categories;
    }

    @PostMapping
    @Operation(summary = "Cadastrar categoria")
    @ApiResponse(responseCode = "201", description = "Categoria criada", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Campos ou parâmetros inválidos",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Bad Request","status":400,"detail":"Verifique o corpo JSON e os parâmetros da solicitação.","code":"invalid_request"}
                            """)))
    @ApiResponse(responseCode = "409", description = "Conflito com o estado do estoque ou registro duplicado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Conflict","status":409,"detail":"Já existe uma categoria com este nome.","code":"duplicate_category"}
                            """)))
    public ResponseEntity<CategoryDtos.View> create(@Valid @RequestBody CategoryDtos.Create request) {
        var category = categories.create(request);
        return ResponseEntity.created(URI.create("/api/categories/" + category.id())).body(category);
    }

    @GetMapping
    @Operation(summary = "Listar categorias", description = "Ordenação por id ou name.")
    @ApiResponse(responseCode = "200", description = "Página de categorias", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Campos ou parâmetros inválidos",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Bad Request","status":400,"detail":"Verifique o corpo JSON e os parâmetros da solicitação.","code":"invalid_request"}
                            """)))
    public PageResponse<CategoryDtos.View> list(
            @ParameterObject @PageableDefault(size = 20, sort = "id") Pageable page) {
        return categories.list(page);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar categoria por ID")
    @ApiResponse(responseCode = "200", description = "Categoria encontrada", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Recurso não encontrado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Not Found","status":404,"detail":"Categoria não encontrada.","code":"category_not_found"}
                            """)))
    public CategoryDtos.View get(@PathVariable long id) {
        return categories.get(id);
    }
}
