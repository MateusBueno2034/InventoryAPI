package com.inventoryapi.controller;

import com.inventoryapi.dto.MovementDtos;
import com.inventoryapi.dto.PageResponse;
import com.inventoryapi.service.StockService;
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
import org.springframework.data.domain.Sort;
import com.inventoryapi.dto.ApiProblem;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/products/{productId}/movements", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Movimentações")
public class StockController {
    private final StockService stock;

    public StockController(StockService stock) {
        this.stock = stock;
    }

    @PostMapping
    @Operation(summary = "Registrar entrada, saída ou ajuste",
            description = "ENTRY e EXIT recebem unidades positivas. ADJUSTMENT recebe o saldo final, inclusive zero.")
    @ApiResponse(responseCode = "201", description = "Movimentação registrada", useReturnTypeSchema = true)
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
                            {"type":"about:blank","title":"Conflict","status":409,"detail":"Saldo insuficiente ou acima do limite permitido.","code":"stock_out_of_range"}
                            """)))
    public ResponseEntity<MovementDtos.View> move(@PathVariable long productId,
                                                  @Valid @RequestBody MovementDtos.Create request) {
        var movement = stock.move(productId, request);
        var location = URI.create("/api/products/" + productId + "/movements/" + movement.id());
        return ResponseEntity.created(location).body(movement);
    }

    @GetMapping
    @Operation(summary = "Consultar histórico de movimentações de um produto",
            description = "Ordenação por id, occurredAt, type ou quantity.")
    @ApiResponse(responseCode = "200", description = "Página do histórico", useReturnTypeSchema = true)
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
    public PageResponse<MovementDtos.View> history(@PathVariable long productId,
            @ParameterObject @PageableDefault(size = 20, sort = {"occurredAt", "id"}, direction = Sort.Direction.DESC)
            Pageable page) {
        return stock.history(productId, page);
    }

    @GetMapping("/{movementId}")
    @Operation(summary = "Consultar movimentação por ID")
    @ApiResponse(responseCode = "200", description = "Movimentação encontrada", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Recurso não encontrado",
            content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblem.class),
                    examples = @ExampleObject(value = """
                            {"type":"about:blank","title":"Not Found","status":404,"detail":"Produto não encontrado.","code":"product_not_found"}
                            """)))
    public MovementDtos.View get(@PathVariable long productId, @PathVariable long movementId) {
        return stock.get(productId, movementId);
    }
}
