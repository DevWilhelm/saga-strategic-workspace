package com.rin.sagasia.repository.spec;

import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.FollowUp;
import com.rin.sagasia.enums.ContactStatus;
import com.rin.sagasia.enums.RelationshipStatus;
import com.rin.sagasia.enums.Tier;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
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

/** The contact list and export filters, run in SQL. */
public final class ContactSpecifications {

    private ContactSpecifications() {
    }

    public record Filter(
            String q,
            UUID companyId,
            String stage,
            String country,
            String department,
            Tier tier,
            RelationshipStatus relationshipStatus,
            ContactStatus status,
            UUID ownerId,
            String closed,
            String followUp
    ) {
    }

    public static Specification<Contact> matching(Filter f, Sort sort, LocalDate today) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            Join<Object, Object> company = root.join("company", JoinType.LEFT);

            if (f.companyId() != null) {
                where.add(cb.equal(company.get("id"), f.companyId()));
            }
            if (hasText(f.stage())) {
                where.add(equalsIgnoreCase(cb, root.get("stage"), f.stage()));
            }
            if (hasText(f.country())) {
                // The contact's own country, or its company's when the contact has none.
                where.add(equalsIgnoreCase(cb,
                        cb.coalesce(root.<String>get("country"), company.<String>get("country")), f.country()));
            }
            if (hasText(f.department())) {
                String pattern = containsPattern(f.department());
                where.add(cb.or(
                        containsIgnoreCase(cb, root.get("department"), pattern),
                        containsIgnoreCase(cb, root.get("targetRole"), pattern),
                        containsIgnoreCase(cb, root.get("personaCategory"), pattern),
                        containsIgnoreCase(cb, root.get("roleKeyword"), pattern)));
            }
            if (f.tier() != null) {
                where.add(cb.equal(root.get("tier"), f.tier()));
            }
            if (f.relationshipStatus() != null) {
                where.add(cb.equal(root.get("relationshipStatus"), f.relationshipStatus()));
            }
            if (f.status() != null) {
                where.add(cb.equal(root.get("status"), f.status()));
            }
            if (f.ownerId() != null) {
                where.add(cb.equal(root.get("owner").get("id"), f.ownerId()));
            }
            if (hasText(f.closed())) {
                String closed = f.closed().trim().toUpperCase(Locale.ROOT);
                if (closed.equals("OPEN")) {
                    where.add(cb.or(cb.isFalse(root.get("isClosed")), cb.isNull(root.get("isClosed"))));
                } else if (closed.equals("CLOSED")) {
                    where.add(cb.isTrue(root.get("isClosed")));
                }
            }
            if (hasText(f.followUp()) && !"ALL".equalsIgnoreCase(f.followUp().trim())) {
                Predicate schedule = followUpSchedule(f.followUp().trim().toUpperCase(Locale.ROOT), root, query, cb, today);
                if (schedule != null) {
                    where.add(schedule);
                }
            }
            if (hasText(f.q())) {
                String pattern = containsPattern(f.q());
                where.add(cb.or(
                        containsIgnoreCase(cb, root.get("name"), pattern),
                        containsIgnoreCase(cb, root.get("email"), pattern),
                        containsIgnoreCase(cb, root.get("phone"), pattern),
                        containsIgnoreCase(cb, root.get("phoneNo"), pattern),
                        containsIgnoreCase(cb, root.get("targetRole"), pattern),
                        containsIgnoreCase(cb, root.get("personaCategory"), pattern),
                        containsIgnoreCase(cb, root.get("roleKeyword"), pattern),
                        containsIgnoreCase(cb, root.get("linkedinSearchName"), pattern),
                        containsIgnoreCase(cb, root.get("note"), pattern),
                        containsIgnoreCase(cb, root.get("remark"), pattern),
                        containsIgnoreCase(cb, company.get("name"), pattern)));
            }

            if (!isCountQuery(query)) {
                query.orderBy(orderFor(sort, root, company, cb));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
    }

    /**
     * The follow-up schedule filter, on the contact's next due date: the earliest due date
     * among its open follow-ups. One subquery instead of one query per contact.
     */
    private static Predicate followUpSchedule(String schedule, Root<Contact> root, CriteriaQuery<?> query,
                                              CriteriaBuilder cb, LocalDate today) {
        Subquery<LocalDate> next = query.subquery(LocalDate.class);
        Root<FollowUp> f = next.from(FollowUp.class);
        Expression<LocalDate> due = f.get("dueDate");
        next.select(cb.least(due)).where(
                cb.equal(f.get("contact"), root),
                cb.or(cb.isFalse(f.get("isDone")), cb.isNull(f.get("isDone"))),
                cb.isNotNull(due));
        return switch (schedule) {
            case "OVERDUE" -> cb.lessThan(next, today);
            case "DUE_THIS_WEEK" -> cb.and(
                    cb.greaterThanOrEqualTo(next, today),
                    cb.lessThanOrEqualTo(next, today.plusDays(7)));
            case "UPCOMING" -> cb.greaterThanOrEqualTo(next, today);
            case "NONE" -> cb.isNull(next);
            default -> null;
        };
    }

    private static List<Order> orderFor(Sort sort, Root<Contact> root, Join<Object, Object> company, CriteriaBuilder cb) {
        List<Order> orders = new ArrayList<>();
        Sort.Order order = (sort != null && sort.isSorted()) ? sort.iterator().next() : null;
        if (order == null) {
            orders.addAll(nullsLast(cb, root.get("updatedDate"), true));
        } else {
            Expression<?> key = switch (order.getProperty().toLowerCase(Locale.ROOT)) {
                case "createddate", "createdat" -> root.get("createdDate");
                case "updateddate", "updatedat" -> root.get("updatedDate");
                case "tier" -> root.get("tier");
                case "relationshipstatus" -> root.get("relationshipStatus");
                case "status" -> root.get("status");
                case "stage" -> cb.lower(root.get("stage"));
                case "companyname", "company" -> cb.lower(company.get("name"));
                default -> cb.lower(root.get("name"));
            };
            orders.addAll(nullsLast(cb, key, order.isDescending()));
        }
        orders.add(cb.asc(root.get("id")));
        return orders;
    }
}
