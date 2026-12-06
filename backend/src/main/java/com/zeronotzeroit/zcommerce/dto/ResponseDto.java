package com.zeronotzeroit.zcommerce.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResponseDto<T>(long timestamp, int statusCode, String status, String message, T content,
                             Integer numberOfElement, Long rowCount, Pagination pagination,
                             List<ErrorResponseDTO> errorResponseDTO) {
    public record Pagination(int page, int size, long totalPages, boolean hasNext, boolean hasPrevious) {}
}
