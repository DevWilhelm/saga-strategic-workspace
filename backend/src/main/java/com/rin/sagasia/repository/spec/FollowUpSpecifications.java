package com.rin.sagasia.repository.spec;

import com.rin.sagasia.entity.FollowUp;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static com.rin.sagasia.repository.spec.SpecSupport.containsIgnoreCase;
import static com.rin.sagasia.repository.spec.SpecSupport.containsPattern;
import static com.rin.sagasia.repository.spec.SpecSupport.hasText;
import static com.rin.sagasia.repository.spec.SpecSupport.isCountQuery;
import static com.rin.sagasia.repository.spec.SpecSupport.nullsLast;

/** The follow-up list filters, run in SQL. */
public final class FollowUpSpecifications {

    private FollowUpSpecifications() {
    }

    /**
     * @param state done, overdue, today, week or upcoming (as calculateState names them);
     *              blank or "all" means every open follow-up.
     */
    public static Specification<FollowUp> matching(String q, String state, UUID ownerId, UUID contactId,
                                                   Sort sort, LocalDate today) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            Join<Object, Object> contact = root.join("contact", JoinType.LEFT);

            if (contactId != null) {
                where.add(cb.equal(contact.get("id"), contactId));
            }
            if (ownerId != null) {
                where.add(cb.equal(root.get("owner").get("id"), ownerId));
            }
            where.add(statePredicate(state, root, cb, today));
            if (hasText(q)) {
                Join<Object, Object> company = contact.join("company", JoinType.LEFT);
                String pattern = containsPattern(q);
                where.add(cb.or(
                        containsIgnoreCase(cb, root.get("action"), pattern),
                        containsIgnoreCase(cb, contact.get("name"), pattern),
                        containsIgnoreCase(cb, company.get("name"), pattern)));
            }

            if (!isCountQuery(query)) {
                query.orderBy(orderFor(sort, root, contact, cb));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
    }

    private static Predicate statePredicate(String state, Root<FollowUp> root, CriteriaBuilder cb, LocalDate today) {
        Path<Boolean> isDone = root.get("isDone");
        Path<LocalDate> due = root.get("dueDate");
        Predicate open = cb.or(cb.isFalse(isDone), cb.isNull(isDone));
        String s = hasText(state) ? state.trim().toLowerCase(Locale.ROOT) : "all";
        LocalDate weekEnd = today.plusDays(7);
        return switch (s) {
            case "done" -> cb.isTrue(isDone);
            case "overdue" -> cb.and(open, cb.lessThan(due, today));
            case "today" -> cb.and(open, cb.equal(due, today));
            case "week" -> cb.and(open, cb.greaterThan(due, today), cb.lessThanOrEqualTo(due, weekEnd));
            // Undated open follow-ups count as upcoming, as calculateState does.
            case "upcoming" -> cb.and(open, cb.or(cb.isNull(due), cb.greaterThan(due, weekEnd)));
            case "all" -> open;
            // An unknown state matched nothing in the old in-memory filter.
            default -> cb.disjunction();
        };
    }

    private static List<Order> orderFor(Sort sort, Root<FollowUp> root, Join<Object, Object> contact, CriteriaBuilder cb) {
        List<Order> orders = new ArrayList<>();
        Sort.Order order = (sort != null && sort.isSorted()) ? sort.iterator().next() : null;
        boolean desc = order != null && order.isDescending();
        String property = order != null ? order.getProperty().toLowerCase(Locale.ROOT) : "duedate";
        Expression<?> key = switch (property) {
            case "contactname" -> cb.lower(contact.get("name"));
            case "ownername" -> cb.lower(root.join("owner", JoinType.LEFT).get("name"));
            case "donedate" -> root.get("doneDate");
            case "lastcontacteddate", "lastcontacted" -> cb.<LocalDate>selectCase()
                    .when(cb.and(cb.isTrue(root.get("isDone")), cb.isNotNull(root.get("doneDate"))), root.<LocalDate>get("doneDate"))
                    .otherwise(root.<LocalDate>get("lastContactedDate"));
            default -> root.get("dueDate");
        };
        orders.addAll(nullsLast(cb, key, desc));
        orders.add(cb.asc(root.get("id")));
        return orders;
    }
}
