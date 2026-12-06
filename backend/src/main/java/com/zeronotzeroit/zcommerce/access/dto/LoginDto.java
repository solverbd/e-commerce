package com.zeronotzeroit.zcommerce.access.dto;

import static com.zeronotzeroit.zcommerce.authentication.Credentials.MAX_PASSWORD_CHARS;

import jakarta.validation.constraints.*;

/** Credentials are never a persistence model, audit field, URL parameter, or log message. */
public record LoginDto(@NotBlank @Size(max = 120) String username, @NotNull @Size(max = MAX_PASSWORD_CHARS) String password) {
    @Override public String toString() { return "LoginDto[redacted]"; }
}
