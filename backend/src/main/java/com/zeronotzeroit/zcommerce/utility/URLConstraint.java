package com.zeronotzeroit.zcommerce.utility;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/** Shared MVC/security route names. New JSON clients use V1; API is the existing wire contract. */
public final class URLConstraint {
    private URLConstraint() {}
    public static final String API = "/api", V1 = API + "/v1";
    public static final String STAFF = "/staff", STUDIO = STAFF + "/studio", BACKUPS = STUDIO + "/backups",
        REPORTS = STAFF + "/reports", PAYMENTS = "/payments";
    public static final class Auth {
        private Auth() {}
        public static final String ROOT = V1 + "/auth", LOGIN = "/login", DESK_LOGIN = "/desk/login", LOGOUT = "/logout";
    }
    public static final class Product {
        private Product() {}
        public static final String ROOT = V1 + "/product", CREATE = "/create", UPDATE = "/update/{id}",
            DELETE = "/delete/{id}", DETAILS = "/details/{id}", ALL = "/all-products";
    }
    private static final PathPatternRequestMatcher VERSIONED = PathPatternRequestMatcher.withDefaults().matcher(V1 + "/**");
    public static boolean versioned(HttpServletRequest request) { return VERSIONED.matches(request); }
}
