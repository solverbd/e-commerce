package com.fruitpop.market.dto;

/** Field name and a safe explanation; never echo the submitted value (especially credentials). */
public record ErrorResponseDTO(String field, String message) {}
