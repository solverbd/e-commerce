package com.zeronotzeroit.zcommerce.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zeronotzeroit.zcommerce.utility.ResponseBuilder;
import com.zeronotzeroit.zcommerce.utility.URLConstraint;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.List;
import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

@Component
public class SecurityErrors implements AuthenticationEntryPoint, AccessDeniedHandler {
    private final ObjectMapper json;
    private final ResponseBuilder responses;
    public SecurityErrors(ObjectMapper json, ResponseBuilder responses) { this.json = json; this.responses = responses; }

    @Override public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ignored) throws IOException {
        unauthorized(request, response);
    }
    public void unauthorized(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        write(request, response, HttpStatus.UNAUTHORIZED, "Sign in to your workspace.");
    }
    @Override public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ignored) throws IOException {
        write(request, response, HttpStatus.FORBIDDEN, "Your account cannot perform this action.");
    }
    private void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        json.writeValue(response.getOutputStream(), responses.failure(URLConstraint.versioned(request), status, message, List.of()));
    }
}
