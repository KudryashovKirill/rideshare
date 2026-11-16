package com.example.rideshare_rest.exception;

import com.example.rideshare_api_contract.dto.ErrorResponse;
import com.example.rideshare_api_contract.exceptions.NoFreeSeatsException;
import com.example.rideshare_api_contract.exceptions.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String BASE_PROBLEM_URI = "https://api.example.com/problems/";

    @ExceptionHandler(NoFreeSeatsException.class)
    public ResponseEntity<ErrorResponse> handleIsbnConflict(NoFreeSeatsException ex,
                                                            HttpServletRequest req) {
        log.warn("Конфликт свободных мест на {}: {}", req.getRequestURI(), ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(
                        HttpStatus.CONFLICT.value(),
                        BASE_PROBLEM_URI + "free-seats-conflict",
                        "Отсутствие свободных мест",
                        ex.getMessage(),
                        req.getRequestURI(),
                        Instant.now(),
                        null
                ));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleResourceNotFound(
            ResourceNotFoundException ex,
            HttpServletRequest req) {
        log.warn("Ресурс не найден на {}: {}", req.getRequestURI(), ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse(
                        HttpStatus.NOT_FOUND.value(),
                        BASE_PROBLEM_URI + "resource-not-found",
                        "Ресурс не найден",
                        ex.getMessage(),
                        req.getRequestURI(),
                        Instant.now(),
                        null
                ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex,
                                                          HttpServletRequest req) {
        List<ErrorResponse.FieldError> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new ErrorResponse.FieldError(
                        fe.getField(),
                        fe.getRejectedValue(),
                        fe.getDefaultMessage()
                ))
                .toList();

        String detail = fieldErrors.stream()
                .map(fe -> fe.field() + ": " + fe.message())
                .reduce((a, b) -> a + "; " + b)
                .orElse("Ошибка валидации входных данных");

        log.warn("Ошибка валидации на {}: {}", req.getRequestURI(), detail);
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(
                        HttpStatus.BAD_REQUEST.value(),
                        BASE_PROBLEM_URI + "validation-error",
                        "Ошибка валидации",
                        detail,
                        req.getRequestURI(),
                        Instant.now(),
                        fieldErrors
                ));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(
            AccessDeniedException ex,
            HttpServletRequest request) {
        log.warn("Доступ запрещен к {}: {}", request.getRequestURI(), ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(new ErrorResponse(
                        HttpStatus.FORBIDDEN.value(),
                        BASE_PROBLEM_URI + "access-error",
                        "Ошибка доступа к ресурсу",
                        ex.getMessage() != null ? ex.getMessage() : "Произошла ошибка доступа к ресурсу",
                        request.getRequestURI(),
                        Instant.now(),
                        null
                ));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatus(ResponseStatusException ex,
                                                              HttpServletRequest req) {
        int statusCode = ex.getStatusCode().value();
        String reason = ex.getReason() != null ? ex.getReason() : ex.getMessage();
        log.warn("Ошибка статуса {} на {}: {}", statusCode, req.getRequestURI(), reason);

        return ResponseEntity
                .status(ex.getStatusCode())
                .body(new ErrorResponse(
                        statusCode,
                        BASE_PROBLEM_URI + "http-status-" + statusCode,
                        "Ошибка выполнения запроса",
                        reason,
                        req.getRequestURI(),
                        Instant.now(),
                        null
                ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleAll(Exception ex, HttpServletRequest req) {
        log.error("ошибка при обработке запроса [{}] {}:", req.getMethod(), req.getRequestURI(), ex);

        StringBuilder detailBuilder = new StringBuilder();
        detailBuilder.append(ex.getClass().getName()).append(": ").append(ex.getMessage());
        if (ex.getCause() != null) {
            detailBuilder.append(" | Причина: ").append(ex.getCause().getClass().getName())
                    .append(": ").append(ex.getCause().getMessage());
        }

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse(
                        HttpStatus.INTERNAL_SERVER_ERROR.value(),
                        BASE_PROBLEM_URI + "internal-error",
                        "Внутренняя ошибка сервера (" + ex.getClass().getSimpleName() + ")",
                        detailBuilder.toString(),
                        req.getRequestURI(),
                        Instant.now(),
                        null
                ));
    }
}