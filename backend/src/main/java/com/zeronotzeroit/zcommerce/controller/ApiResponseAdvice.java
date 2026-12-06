package com.zeronotzeroit.zcommerce.controller;

import com.zeronotzeroit.zcommerce.dto.ResponseDto;
import com.zeronotzeroit.zcommerce.utility.ResponseBuilder;
import com.zeronotzeroit.zcommerce.utility.URLConstraint;
import org.springframework.core.MethodParameter;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.server.*;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/** One wire boundary for every JSON feature, not a wrapper in each business service. */
@RestControllerAdvice(basePackageClasses = com.zeronotzeroit.zcommerce.ZCommerceApplication.class)
class ApiResponseAdvice implements ResponseBodyAdvice<Object> {
    private final ResponseBuilder responses;
    ApiResponseAdvice(ResponseBuilder responses) { this.responses = responses; }

    @Override
    public boolean supports(MethodParameter type, Class<? extends HttpMessageConverter<?>> converter) {
        return MappingJackson2HttpMessageConverter.class.isAssignableFrom(converter);
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter type, MediaType media,
            Class<? extends HttpMessageConverter<?>> converter, ServerHttpRequest request, ServerHttpResponse response) {
        if (body == null || body instanceof ResponseDto<?> || !URLConstraint.versioned(((ServletServerHttpRequest) request).getServletRequest())) return body;
        HttpStatus status = HttpStatus.valueOf(((ServletServerHttpResponse) response).getServletResponse().getStatus());
        return status.is2xxSuccessful() ? responses.success(status, body) : body;
    }
}
