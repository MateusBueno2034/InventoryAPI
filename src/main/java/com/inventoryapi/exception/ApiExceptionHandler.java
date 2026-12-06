package com.inventoryapi.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(InventoryException.class)
    public ProblemDetail inventory(InventoryException exception) {
        HttpStatus status = switch (exception.getKind()) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case INVALID -> HttpStatus.BAD_REQUEST;
            case CONFLICT -> HttpStatus.CONFLICT;
        };
        return problem(status, exception.getCode(), exception.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail integrity(DataIntegrityViolationException exception) {
        for (Throwable cause = exception.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation) {
                String constraint = violation.getConstraintName();
                if ("uk_products_sku".equals(constraint)) {
                    return problem(HttpStatus.CONFLICT, "duplicate_sku", "Já existe um produto com este SKU.");
                }
                if ("uk_categories_name".equals(constraint)) {
                    return problem(HttpStatus.CONFLICT, "duplicate_category", "Já existe uma categoria com este nome.");
                }
                break;
            }
        }
        return problem(HttpStatus.CONFLICT, "integrity_conflict", "A operação viola uma restrição de integridade.");
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body, HttpHeaders headers,
                                                              HttpStatusCode status, WebRequest request) {
        ProblemDetail response = problem(status, "invalid_request", switch (status.value()) {
            case 404 -> "Recurso não encontrado.";
            case 405 -> "Método HTTP não permitido.";
            case 415 -> "Tipo de conteúdo não aceito.";
            default -> status.is5xxServerError() ? "Erro interno ao processar a solicitação."
                    : "Verifique o corpo JSON e os parâmetros da solicitação.";
        });
        if (exception instanceof MethodArgumentNotValidException invalid) {
            response.setProperty("code", "validation_failed");
            response.setDetail("Um ou mais campos são inválidos.");
            response.setProperty("errors", invalid.getBindingResult().getFieldErrors().stream()
                    .map(error -> Map.of("field", error.getField(), "message",
                            error.getDefaultMessage() == null ? "Valor inválido." : error.getDefaultMessage()))
                    .toList());
        }
        return super.handleExceptionInternal(exception, response, headers, status, request);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail internal(Exception exception, HttpServletRequest request) {
        LOG.error("Erro ao processar {}", request.getMethod(), exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "internal_error", "Erro interno ao processar a solicitação.");
    }

    private static ProblemDetail problem(HttpStatusCode status, String code, String detail) {
        ProblemDetail response = ProblemDetail.forStatusAndDetail(status, detail);
        response.setProperty("code", code);
        return response;
    }
}
