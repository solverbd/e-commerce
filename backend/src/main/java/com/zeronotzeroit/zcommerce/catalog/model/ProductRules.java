package com.zeronotzeroit.zcommerce.catalog.model;

import java.math.BigDecimal;

public record ProductRules(boolean featured, int warnAt, BigDecimal unitCost) {
    public static final ProductRules DEFAULTS = new ProductRules(false, 20, BigDecimal.ZERO);
}
