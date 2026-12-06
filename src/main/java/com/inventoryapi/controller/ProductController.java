package com.inventoryapi.controller;

import com.inventoryapi.dto.ProductDtos;
import com.inventoryapi.dto.PageResponse;
import com.inventoryapi.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
@RequestMapping(value = "/api/products", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Produtos")
public class ProductController {
    private final ProductService products;

    public ProductController(ProductService products) {
        this.products = products;
    }

    @PostMapping
    @Operation(summary = "Cadastrar produto e registrar saldo inicial")
    @ApiResponse(responseCode = "201", description = "Produto criado", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Campos ou parâmetros inválidos",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Bad Request","status":400,"detail":"Verifique o corpo JSON e os parâmetros da solicitação.","code":"invalid_request"}
                            """)))
    @ApiResponse(responseCode = "404", description = "Recurso não encontrado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Not Found","status":404,"detail":"Produto não encontrado.","code":"product_not_found"}
                            """)))
    @ApiResponse(responseCode = "409", description = "Conflito com o estado do estoque ou registro duplicado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Conflict","status":409,"detail":"Já existe um produto com este SKU.","code":"duplicate_sku"}
                            """)))
    public ResponseEntity<ProductDtos.View> create(@Valid @RequestBody ProductDtos.Create request) {
        var product = products.create(request);
        return ResponseEntity.created(URI.create("/api/products/" + product.id())).body(product);
    }

    @GetMapping
    @Operation(summary = "Pesquisar produtos",
            description = "Combine os filtros. Use sort=campo,asc ou sort=campo,desc. "
                    + "Campos: id, sku, name, quantity, minimumQuantity, costPrice, salePrice, createdAt, updatedAt.")
    @ApiResponse(responseCode = "200", description = "Página de produtos", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Campos ou parâmetros inválidos",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Bad Request","status":400,"detail":"Verifique o corpo JSON e os parâmetros da solicitação.","code":"invalid_request"}
                            """)))
    public PageResponse<ProductDtos.View> list(
            @Parameter(description = "Trecho do nome, sem distinção de maiúsculas", example = "caderno")
            @RequestParam(required = false) String name,
            @Parameter(description = "SKU exato, sem distinção de maiúsculas", example = "CAD-A5")
            @RequestParam(required = false) String sku,
            @Parameter(description = "ID da categoria", example = "1")
            @RequestParam(required = false) Long categoryId,
            @Parameter(description = "Filtrar por situação", example = "true")
            @RequestParam(required = false) Boolean active,
            @ParameterObject @PageableDefault(size = 20, sort = "id") Pageable page) {
        return products.list(name, sku, categoryId, active, page);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar produto por ID")
    @ApiResponse(responseCode = "200", description = "Produto encontrado", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Recurso não encontrado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Not Found","status":404,"detail":"Produto não encontrado.","code":"product_not_found"}
                            """)))
    public ProductDtos.View get(@PathVariable long id) {
        return products.get(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualizar dados cadastrais do produto")
    @ApiResponse(responseCode = "200", description = "Produto atualizado", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Campos ou parâmetros inválidos",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Bad Request","status":400,"detail":"Verifique o corpo JSON e os parâmetros da solicitação.","code":"invalid_request"}
                            """)))
    @ApiResponse(responseCode = "404", description = "Recurso não encontrado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Not Found","status":404,"detail":"Produto não encontrado.","code":"product_not_found"}
                            """)))
    @ApiResponse(responseCode = "409", description = "Conflito com o estado do estoque ou registro duplicado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Conflict","status":409,"detail":"Já existe um produto com este SKU.","code":"duplicate_sku"}
                            """)))
    public ProductDtos.View update(@PathVariable long id, @Valid @RequestBody ProductDtos.Update request) {
        return products.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Desativar produto e preservar seu histórico")
    @ApiResponse(responseCode = "204", description = "Produto desativado", content = @Content())
    @ApiResponse(responseCode = "404", description = "Recurso não encontrado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Not Found","status":404,"detail":"Produto não encontrado.","code":"product_not_found"}
                            """)))
    public ResponseEntity<Void> deactivate(@PathVariable long id) {
        products.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/low-stock")
    @Operation(summary = "Consultar produtos ativos com saldo menor ou igual ao mínimo")
    @ApiResponse(responseCode = "200", description = "Página de produtos com estoque baixo", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Campos ou parâmetros inválidos",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Bad Request","status":400,"detail":"Verifique o corpo JSON e os parâmetros da solicitação.","code":"invalid_request"}
                            """)))
    public PageResponse<ProductDtos.View> lowStock(
            @ParameterObject @PageableDefault(size = 20, sort = "id") Pageable page) {
        return products.lowStock(page);
    }

    @GetMapping("/summary")
    @Operation(summary = "Consolidar unidades e valores do estoque ativo")
    @ApiResponse(responseCode = "200", description = "Resumo do estoque", useReturnTypeSchema = true)
    public ProductDtos.Summary summary() {
        return products.summary();
    }
}
