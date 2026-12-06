package com.zeronotzeroit.zcommerce.utility;

import static org.junit.jupiter.api.Assertions.*;
import com.zeronotzeroit.zcommerce.model.*;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ResponseBuilderTest {
    private final ResponseBuilder builder = new ResponseBuilder(Clock.fixed(Instant.ofEpochMilli(1000), ZoneOffset.UTC));

    @Test void countsRowsRatherThanFieldsAndKeepsTotalOnAnEmptyPage() {
        var page = builder.success(HttpStatus.OK, PageResult.of(List.of(), new PageQuery(2, 2), 3));
        assertEquals(0, page.numberOfElement());
        assertEquals(3L, page.rowCount());
        assertEquals(2, page.pagination().totalPages());
        assertFalse(page.pagination().hasNext());
        assertEquals(1000, page.timestamp());
    }

    @Test void singletonBuilderDoesNotCarryCountsBetweenResponses() {
        assertEquals(2, builder.success(HttpStatus.OK, List.of("a", "b")).numberOfElement());
        var next = builder.success(HttpStatus.CREATED, "new-id");
        assertEquals(201, next.statusCode());
        assertEquals("Created", next.status());
        assertNull(next.rowCount());
        assertNull(next.numberOfElement());
    }
}
