package com.zeronotzeroit.zcommerce.dto;

/** Field name and a safe explanation; never echo the submitted value (especially credentials). */
public record ErrorResponseDTO(String field, String message) {}
