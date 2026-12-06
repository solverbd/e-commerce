package com.zeronotzeroit.zcommerce.model;

import static com.zeronotzeroit.zcommerce.utility.Inputs.num;
import static com.zeronotzeroit.zcommerce.utility.Inputs.require;

import java.util.Map;

/** Zero-based offset pagination, bounded before executing any collection query. */
public record PageQuery(int page, int size) {
    public static final int DEFAULT_SIZE = 25;
    public static final int MAX_SIZE = 100;
    public PageQuery {
        require(page >= 0 && page <= 100000, "Page must be between 0 and 100000.");
        require(size >= 1 && size <= MAX_SIZE, "Page size must be between 1 and 100.");
    }
    public static PageQuery from(Map<String, String> params) {
        return new PageQuery(params.containsKey("page") ? num(params, "page", 0, 100000) : 0,
            params.containsKey("size") ? num(params, "size", 1, MAX_SIZE) : DEFAULT_SIZE);
    }
    public int offset() { return page * size; }
}
