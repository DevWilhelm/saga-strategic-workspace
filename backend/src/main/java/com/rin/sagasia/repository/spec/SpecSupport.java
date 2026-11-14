package com.rin.sagasia.repository.spec;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Helpers shared by the list Specifications, which replace "load the whole table, then
 * filter, sort and page in Java" with one SQL query per page.
 */
final class SpecSupport {

    private SpecSupport() {
    }

    static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /** A LIKE pattern for case-insensitive "contains", with %, _ and \ in the input escaped. */
    static String containsPattern(String value) {
        String escaped = value.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    static Predicate containsIgnoreCase(CriteriaBuilder cb, Expression<String> field, String pattern) {
        return cb.like(cb.lower(field), pattern, '\\');
    }

    static Predicate equalsIgnoreCase(CriteriaBuilder cb, Expression<String> field, String value) {
        return cb.equal(cb.lower(field), value.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Applies ORDER BY only to the row query. Spring Data runs the same Specification for the
     * page's count query, where an ORDER BY on non-aggregated columns is invalid SQL.
     */
    static boolean isCountQuery(CriteriaQuery<?> query) {
        Class<?> type = query.getResultType();
        return type == Long.class || type == long.class;
    }

    /** Orders by `sortKey`, with NULLs last in both directions (as the in-memory sorts did). */
    static List<Order> nullsLast(CriteriaBuilder cb, Expression<?> sortKey, boolean descending) {
        List<Order> orders = new ArrayList<>();
        orders.add(cb.asc(cb.selectCase().when(cb.isNull(sortKey), 1).otherwise(0)));
        orders.add(descending ? cb.desc(sortKey) : cb.asc(sortKey));
        return orders;
    }
}
