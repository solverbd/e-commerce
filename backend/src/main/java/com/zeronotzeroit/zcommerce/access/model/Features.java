package com.zeronotzeroit.zcommerce.access.model;

import com.zeronotzeroit.zcommerce.authentication.StaffRole;
import java.util.*;

/** Stable keys shared by HTTP policy, workspace projections and menu discovery. A grant cannot widen a role's scope. */
public final class Features {

    private Features() {}

    public static final Set<String> BUSINESS = Set.of(
        "overview",
        "orders",
        "customers",
        "inventory",
        "vendors",
        "settings",
        "health",
        "integrations",
        "books",
        "documents",
        "team",
        "reports",
        "poster",
        "news",
        "desk",
        "reviews",
        "backups",
        "access"
    );

    public static Set<String> ceiling(StaffRole role) {
        return switch (role) {
            case SUPER_ADMIN, SUPER_MANAGEMENT, MANAGER, ADMIN -> BUSINESS;
            case ACCOUNTANT -> Set.of("overview","books","documents","reports");
            case DIGITAL_MARKETER -> Set.of("overview","poster","news","reports");
            case PRODUCT_MANAGER -> Set.of("overview","inventory","poster","reviews","reports");
            case CUSTOMER_SERVICE -> Set.of("desk","reviews");
            case SALESPERSON -> Set.of("overview","orders","documents","reports");
            case VENDOR -> Set.of("overview", "orders", "vendors", "inventory", "reports", "poster");
            case REPRESENTATIVE -> Set.of("desk");
        };
    }
}
