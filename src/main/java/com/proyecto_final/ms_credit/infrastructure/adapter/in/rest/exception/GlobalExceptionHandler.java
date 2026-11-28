package com.proyecto_final.ms_credit.infrastructure.adapter.in.rest.exception;

import com.proyecto_final.ms_credit.domain.exception.CreditNotFoundException;
import com.proyecto_final.ms_credit.domain.exception.CustomerNotFoundException;
import com.proyecto_final.ms_credit.domain.exception.CustomerServiceUnavailableException;
import com.proyecto_final.ms_credit.domain.exception.InvalidCreditConditionsException;
import com.proyecto_final.ms_credit.domain.exception.MaxCreditsExceededException;
import com.proyecto_final.ms_credit.infrastructure.adapter.in.rest.dto.response.ErrorResponseDto;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Traduce las excepciones del dominio y de validación a respuestas HTTP con formato uniforme.
 */
@RestControllerAdvice
@Slf4j
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final Clock clock;

    /**
     * Crédito inexistente: 404.
     */
    @ExceptionHandler(CreditNotFoundException.class)
    public ResponseEntity<ErrorResponseDto> handleNotFound(CreditNotFoundException exception) {
        return buildResponse(HttpStatus.NOT_FOUND, exception.getMessage(), List.of());
    }

    /**
     * Máximo de créditos del tipo alcanzado: 409.
     */
    @ExceptionHandler(MaxCreditsExceededException.class)
    public ResponseEntity<ErrorResponseDto> handleMaxCreditsExceeded(MaxCreditsExceededException exception) {
        return buildResponse(HttpStatus.CONFLICT, exception.getMessage(), List.of());
    }

    /**
     * Reglas de negocio incumplidas (cliente inexistente o montos que no corresponden al tipo): 422.
     * Un solo handler evita repetir el mismo código.
     */
    @ExceptionHandler({
            CustomerNotFoundException.class,
            InvalidCreditConditionsException.class
    })
    public ResponseEntity<ErrorResponseDto> handleBusinessRuleViolation(RuntimeException exception) {
        return buildResponse(HttpStatus.UNPROCESSABLE_CONTENT, exception.getMessage(), List.of());
    }

    /**
     * ms-customer no disponible (caído, timeout o circuit breaker abierto): 503.
     */
    @ExceptionHandler(CustomerServiceUnavailableException.class)
    public ResponseEntity<ErrorResponseDto> handleCustomerServiceUnavailable(
            CustomerServiceUnavailableException exception) {
        return buildResponse(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage(), List.of());
    }

    /**
     * límite de tasa (rate limit) excedido al consultar ms-customer: 429.
     */
    @ExceptionHandler(RequestNotPermitted.class)
    public ResponseEntity<ErrorResponseDto> handleRateLimitExceeded(RequestNotPermitted exception) {
        log.warn("Rate limit exceeded: {}", exception.getMessage());
        return buildResponse(HttpStatus.TOO_MANY_REQUESTS, "Too many requests, try again later", List.of());
    }

    /**
     * Fallo de las validaciones del DTO (@Valid): 400 con el detalle de cada campo.
     */
    @ExceptionHandler(WebExchangeBindException.class)
    public ResponseEntity<ErrorResponseDto> handleValidation(WebExchangeBindException exception) {
        List<String> details = exception.getFieldErrors().stream()
                .map(fieldError -> fieldError.getField() + ": " + fieldError.getDefaultMessage())
                .toList();
        log.warn("Request validation failed: {}", details);
        return buildResponse(HttpStatus.BAD_REQUEST, "Validation failed", details);
    }

    /**
     * Cuerpo ilegible (JSON mal formado o valor de enum inexistente): 400.
     */
    @ExceptionHandler(ServerWebInputException.class)
    public ResponseEntity<ErrorResponseDto> handleUnreadableBody(ServerWebInputException exception) {
        log.warn("Unreadable request body: {}", exception.getReason());
        return buildResponse(HttpStatus.BAD_REQUEST, "Malformed request body", List.of());
    }

    /**
     * Errores HTTP propios del framework (ruta inexistente, método no permitido, etc.):
     * se respeta el código que trae la excepción.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponseDto> handleResponseStatus(ResponseStatusException exception) {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        log.warn("Request rejected with status {}: {}", status.value(), exception.getReason());
        return buildResponse(status, exception.getReason(), List.of());
    }

    /**
     * Cualquier otro error no contemplado: 500 sin exponer detalles internos.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponseDto> handleUnexpected(Exception exception) {
        log.error("Unexpected error", exception);
        return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", List.of());
    }

    /**
     * Construye la respuesta de error uniforme (evita repetir el armado en cada handler).
     */
    private ResponseEntity<ErrorResponseDto> buildResponse(
            HttpStatus status, String message, List<String> details) {
        ErrorResponseDto body = new ErrorResponseDto(
                Instant.now(clock), status.value(), status.getReasonPhrase(), message, details);
        return ResponseEntity.status(status).body(body);
    }
}