package com.zeronotzeroit.zcommerce.controller;

import com.zeronotzeroit.zcommerce.dto.ErrorResponseDTO;
import com.zeronotzeroit.zcommerce.utility.ResponseBuilder;
import com.zeronotzeroit.zcommerce.utility.URLConstraint;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Comparator;
import java.util.List;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
class Errors extends ResponseEntityExceptionHandler {
    private final ResponseBuilder responses;
    Errors(ResponseBuilder responses) { this.responses = responses; }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode code, WebRequest webRequest) {
        var request = ((ServletWebRequest) webRequest).getRequest();
        var status = HttpStatus.valueOf(code.value());
        String message = status.getReasonPhrase();
        List<ErrorResponseDTO> fields = List.of();
        if (ex instanceof MethodArgumentNotValidException invalid) {
            message = "Please check the highlighted fields.";
            fields = invalid.getBindingResult().getFieldErrors().stream()
                .map(f -> new ErrorResponseDTO(f.getField(), f.getDefaultMessage()))
                .sorted(Comparator.comparing(ErrorResponseDTO::field)).toList();
        } else if (ex instanceof HandlerMethodValidationException invalid && !invalid.isForReturnValue()) {
            message = "Please check the highlighted fields.";
            fields = invalid.getParameterValidationResults().stream().flatMap(parameter ->
                parameter.getResolvableErrors().stream().map(e -> new ErrorResponseDTO(
                    e instanceof FieldError f ? f.getField() : parameter.getMethodParameter().getParameterName(),
                    e.getDefaultMessage())))
                .sorted(Comparator.comparing(ErrorResponseDTO::field)).toList();
        } else if (ex instanceof HttpMessageNotReadableException) message = "Invalid request body.";
        else if (ex instanceof ResponseStatusException e && e.getReason() != null && !status.is5xxServerError()) message = e.getReason();
        var resultHeaders = new HttpHeaders();
        resultHeaders.putAll(headers);
        if (status == HttpStatus.UNAUTHORIZED) resultHeaders.set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        return new ResponseEntity<>(responses.failure(URLConstraint.versioned(request), status, message, fields), resultHeaders, status);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Object> conflict(HttpServletRequest request) {
        return error(request, HttpStatus.CONFLICT, "The change conflicts with an existing record.");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> unexpected(Exception ex, HttpServletRequest request) {
        // Exception messages, SQL arguments, and request bodies can contain credentials or customer data.
        LoggerFactory.getLogger(Errors.class).error("Request failed ({})", ex.getClass().getSimpleName());
        return error(request, HttpStatus.INTERNAL_SERVER_ERROR, "The store could not complete this request.");
    }

    private ResponseEntity<Object> error(HttpServletRequest request, HttpStatus status, String message) {
        return ResponseEntity.status(status).body(responses.failure(URLConstraint.versioned(request), status, message, List.of()));
    }
}
