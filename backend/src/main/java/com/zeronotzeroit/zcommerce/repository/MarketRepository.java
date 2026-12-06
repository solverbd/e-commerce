package com.zeronotzeroit.zcommerce.repository;

import static org.springframework.http.HttpStatus.*;

import com.zeronotzeroit.zcommerce.model.PageQuery;
import com.zeronotzeroit.zcommerce.model.PageResult;
import java.sql.Timestamp;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
public class MarketRepository {

    private final JdbcTemplate sql;

    MarketRepository(JdbcTemplate sql) {
        this.sql = sql;
    }

    public List<Map<String, Object>> rows(String query, Object... args) {
        return sql.query(
            query,
            (rs, index) -> {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
                    String[] words = rs.getMetaData().getColumnLabel(i).toLowerCase(Locale.ROOT).split("_");
                    String key = words[0];
                    for (int j = 1; j < words.length; j++) key +=
                        Character.toUpperCase(words[j].charAt(0)) + words[j].substring(1);
                    Object value = rs.getObject(i);
                    if (value instanceof Timestamp ts) value = ts.toInstant().toString();
                    else if (value instanceof java.time.LocalDateTime dt) value = dt
                        .toInstant(java.time.ZoneOffset.UTC)
                        .toString();
                    row.put(key, value);
                }
                return row;
            },
            args
        );
    }

    public Map<String, Object> one(String q, Object... args) {
        var r = rows(q, args);
        if (r.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "Not found.");
        return r.get(0);
    }

    public String engine() {
        return sql.execute(
            (org.springframework.jdbc.core.ConnectionCallback<String>) c ->
                c.getMetaData().getDatabaseProductName()
        );
    }

    public int count(String q, Object... args) {
        return sql.queryForObject(q, Integer.class, args);
    }

    public long total(String query, Object... args) {
        return sql.queryForObject(query, Long.class, args);
    }

    public List<Map<String, Object>> limited(String sortedSelect, List<?> args, PageQuery page) {
        var bind = new ArrayList<Object>(args);
        bind.add(page.size());
        bind.add(page.offset());
        return rows(sortedSelect + " LIMIT ? OFFSET ?", bind.toArray());
    }

    public PageResult<Map<String, Object>> page(String countSql, String sortedSelect, List<?> args, PageQuery page) {
        long count = total(countSql, args.toArray());
        return PageResult.of(limited(sortedSelect, args, page), page, count);
    }

    public int write(String q, Object... args) {
        return sql.update(q, args);
    }

    public Map<String, Object> settings() {
        return one("SELECT * FROM site_settings WHERE id=1");
    }

    public void scan(String query, org.springframework.jdbc.core.RowCallbackHandler visitor) {
        sql.query(query, visitor);
    }
}
