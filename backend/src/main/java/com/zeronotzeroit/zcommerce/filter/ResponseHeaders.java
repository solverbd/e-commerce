package com.zeronotzeroit.zcommerce.filter;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@org.springframework.core.annotation.Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
class ResponseHeaders extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain chain
    ) throws IOException, ServletException {
        String path = request.getRequestURI();
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "same-origin");
        if (path.startsWith("/api/")) response.setHeader("Cache-Control", "no-store");
        else if (path.startsWith("/assets/") || path.startsWith("/admin/assets/")) response.setHeader(
            "Cache-Control",
            "public, max-age=31536000, immutable"
        );
        else if (path.startsWith("/images/") || path.startsWith("/admin/images/")) response.setHeader("Cache-Control", "public, max-age=86400");
        else response.setHeader("Cache-Control", "no-cache");
        chain.doFilter(request, response);
    }
}
