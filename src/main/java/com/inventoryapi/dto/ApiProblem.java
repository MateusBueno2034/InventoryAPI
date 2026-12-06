package com.inventoryapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.net.URI;
import java.util.List;

@Schema(description = "Resposta application/problem+json com código estável para clientes.")
public record ApiProblem(
        @Schema(example = "about:blank") URI type,
        @Schema(example = "Bad Request") String title,
        @Schema(example = "400") int status,
        @Schema(example = "Um ou mais campos são inválidos.") String detail,
        @Schema(example = "/api/products") URI instance,
        @Schema(example = "validation_failed") String code,
        @Schema(description = "Presente quando a validação dos campos falha.") List<FieldError> errors) {

    public record FieldError(@Schema(example = "sku") String field,
                             @Schema(example = "não deve estar em branco") String message) {}
}
