package com.rin.sagasia.repository.spec;

import com.rin.sagasia.entity.FileEntity;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static com.rin.sagasia.repository.spec.SpecSupport.containsIgnoreCase;
import static com.rin.sagasia.repository.spec.SpecSupport.containsPattern;
import static com.rin.sagasia.repository.spec.SpecSupport.hasText;
import static com.rin.sagasia.repository.spec.SpecSupport.isCountQuery;
import static com.rin.sagasia.repository.spec.SpecSupport.nullsLast;

/** The file list filters, run in SQL. */
public final class FileSpecifications {

    /** "Modified from" dates are calendar days in the office's time zone. */
    private static final ZoneId OFFICE_ZONE = ZoneId.of("Asia/Bangkok");

    private FileSpecifications() {
    }

    public static Specification<FileEntity> matching(String search, UUID userId, UUID accountId, Boolean linked,
                                                     Long minSize, Long maxSize, LocalDate modifiedFrom, Sort sort) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            Join<Object, Object> user = root.join("user", JoinType.LEFT);
            Join<Object, Object> account = root.join("account", JoinType.LEFT);

            if (userId != null) {
                where.add(cb.equal(user.get("id"), userId));
            }
            if (accountId != null) {
                where.add(cb.equal(account.get("id"), accountId));
            }
            if (linked != null) {
                where.add(linked ? cb.isNotNull(root.get("account")) : cb.isNull(root.get("account")));
            }
            if (minSize != null) {
                where.add(cb.greaterThanOrEqualTo(root.get("fileSize"), minSize));
            }
            if (maxSize != null) {
                where.add(cb.lessThan(root.get("fileSize"), maxSize));
            }
            if (modifiedFrom != null) {
                Instant from = modifiedFrom.atStartOfDay(OFFICE_ZONE).toInstant();
                Expression<Instant> touched = cb.coalesce(root.<Instant>get("updatedAt"), root.<Instant>get("createdAt"));
                // Files with neither date were kept by the old filter, so keep them here too.
                where.add(cb.or(cb.isNull(touched), cb.greaterThanOrEqualTo(touched, from)));
            }
            if (hasText(search)) {
                Join<Object, Object> contact = root.join("contact", JoinType.LEFT);
                String pattern = containsPattern(search);
                where.add(cb.or(
                        containsIgnoreCase(cb, root.get("fileName"), pattern),
                        containsIgnoreCase(cb, user.get("name"), pattern),
                        containsIgnoreCase(cb, user.get("email"), pattern),
                        containsIgnoreCase(cb, account.get("name"), pattern),
                        containsIgnoreCase(cb, contact.get("name"), pattern)));
            }

            if (!isCountQuery(query)) {
                List<Order> orders = new ArrayList<>();
                Sort.Order order = (sort != null && sort.isSorted()) ? sort.iterator().next() : null;
                if (order == null) {
                    orders.addAll(nullsLast(cb, root.get("createdAt"), true));
                } else {
                    Expression<?> key = switch (order.getProperty().toLowerCase(Locale.ROOT)) {
                        case "filename" -> cb.lower(root.get("fileName"));
                        case "filesize" -> root.get("fileSize");
                        case "updatedat" -> root.get("updatedAt");
                        case "uploadedby" -> cb.lower(user.get("name"));
                        default -> root.get("createdAt");
                    };
                    orders.addAll(nullsLast(cb, key, order.isDescending()));
                }
                orders.add(cb.asc(root.get("id")));
                query.orderBy(orders);
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
    }
}
