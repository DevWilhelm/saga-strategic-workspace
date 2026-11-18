package com.rin.sagasia.repository.spec;

import com.rin.sagasia.entity.Account;
import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.Tier;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static com.rin.sagasia.repository.spec.SpecSupport.containsIgnoreCase;
import static com.rin.sagasia.repository.spec.SpecSupport.containsPattern;
import static com.rin.sagasia.repository.spec.SpecSupport.equalsIgnoreCase;
import static com.rin.sagasia.repository.spec.SpecSupport.hasText;
import static com.rin.sagasia.repository.spec.SpecSupport.isCountQuery;
import static com.rin.sagasia.repository.spec.SpecSupport.nullsLast;

/** The account list and export filters, run in SQL. */
public final class AccountSpecifications {

    private AccountSpecifications() {
    }

    public record Filter(
            String q,
            String stage,
            String businessLine,
            UUID businessLineId,
            UUID categoryId,
            UUID subCategoryId,
            UUID serviceId,
            Tier tier,
            DealSide dealSide,
            UUID ownerId,
            String country,
            AccountStatus status
    ) {
    }

    /**
     * Filters as the old in-memory list did, plus the ordering for `sort`
     * (unsorted: most recently updated first).
     */
    public static Specification<Account> matching(Filter f, Sort sort) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();

            if (hasText(f.stage())) {
                where.add(equalsIgnoreCase(cb, root.get("stage"), f.stage()));
            }
            if (f.businessLineId() != null) {
                where.add(cb.equal(root.get("businessLineEntity").get("id"), f.businessLineId()));
            }
            if (hasText(f.businessLine())) {
                UUID parsed = parseUuid(f.businessLine());
                if (parsed != null) {
                    where.add(cb.equal(root.get("businessLineEntity").get("id"), parsed));
                } else {
                    // A name: match the Service's name or the legacy business-line text.
                    Join<Object, Object> bl = root.join("businessLineEntity", JoinType.LEFT);
                    String pattern = containsPattern(f.businessLine());
                    where.add(cb.or(
                            containsIgnoreCase(cb, root.get("businessLine"), pattern),
                            containsIgnoreCase(cb, bl.get("name"), pattern)));
                }
            }
            if (f.categoryId() != null) {
                where.add(cb.equal(root.get("category").get("id"), f.categoryId()));
            }
            if (f.subCategoryId() != null) {
                where.add(cb.equal(root.get("subCategory").get("id"), f.subCategoryId()));
            }
            if (f.serviceId() != null) {
                where.add(cb.equal(root.get("service").get("id"), f.serviceId()));
            }
            if (f.tier() != null) {
                where.add(cb.equal(root.get("tier"), f.tier()));
            }
            if (f.dealSide() != null) {
                where.add(cb.equal(root.get("dealSide"), f.dealSide()));
            }
            if (f.ownerId() != null) {
                where.add(cb.equal(root.get("owner").get("id"), f.ownerId()));
            }
            if (hasText(f.country())) {
                where.add(equalsIgnoreCase(cb, root.get("country"), f.country()));
            }
            if (f.status() != null) {
                where.add(cb.equal(root.get("status"), f.status()));
            }
            if (hasText(f.q())) {
                String pattern = containsPattern(f.q());
                where.add(cb.or(
                        containsIgnoreCase(cb, root.get("name"), pattern),
                        containsIgnoreCase(cb, root.get("country"), pattern),
                        containsIgnoreCase(cb, root.get("websiteUrl"), pattern),
                        containsIgnoreCase(cb, root.get("fundInfo"), pattern),
                        containsIgnoreCase(cb, root.get("note"), pattern),
                        containsIgnoreCase(cb, root.get("sourceRef"), pattern),
                        // contact_mapping is a bigint: as() is only a Java type hint and leaves lower(bigint)
                        // in the SQL, which PostgreSQL rejects. cast() emits a real SQL cast to text.
                        containsIgnoreCase(cb, root.<Long>get("contactMapping").cast(String.class), pattern)));
            }

            if (!isCountQuery(query)) {
                query.orderBy(orderFor(sort, root, cb));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
    }

    private static List<Order> orderFor(Sort sort, jakarta.persistence.criteria.Root<Account> root,
                                        jakarta.persistence.criteria.CriteriaBuilder cb) {
        List<Order> orders = new ArrayList<>();
        Sort.Order order = (sort != null && sort.isSorted()) ? sort.iterator().next() : null;
        if (order == null) {
            orders.addAll(nullsLast(cb, root.get("updatedDate"), true));
        } else {
            boolean desc = order.isDescending();
            Expression<?> key = switch (order.getProperty().toLowerCase(Locale.ROOT)) {
                case "createddate", "createdat" -> root.get("createdDate");
                case "updateddate", "updatedat" -> root.get("updatedDate");
                case "tier" -> root.get("tier");
                case "status" -> root.get("status");
                case "stage" -> cb.lower(root.get("stage"));
                case "country" -> cb.lower(root.get("country"));
                default -> cb.lower(root.get("name"));
            };
            orders.addAll(nullsLast(cb, key, desc));
        }
        orders.add(cb.asc(root.get("id"))); // stable paging when sort keys tie
        return orders;
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
