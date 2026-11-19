package com.fruitpop.market.model;

import java.util.List;

public record PageResult<T>(List<T> content, int page, int size, long totalElements, long totalPages,
                            boolean hasNext, boolean hasPrevious) {
    public static <T> PageResult<T> of(List<T> items, PageQuery query, long count) {
        long pages = count == 0 ? 0 : 1 + (count - 1) / query.size();
        return new PageResult<>(List.copyOf(items), query.page(), query.size(), count, pages,
            query.page() + 1 < pages, query.page() > 0);
    }
}
