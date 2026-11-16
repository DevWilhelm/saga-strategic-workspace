package com.rin.sagasia.repository.spec;

import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.FollowUp;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.Tier;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static com.rin.sagasia.repository.spec.SpecSupport.equalsIgnoreCase;
import static com.rin.sagasia.repository.spec.SpecSupport.isCountQuery;

/**
 * The dashboard filters, run in SQL. They replace loading every account, contact and follow-up
 * and filtering in Java. Each query also fetches the relations the dashboard reads, so building
 * the response doesn't load them one row at a time.
 */
public final class DashboardSpecifications {

    private DashboardSpecifications() {
    }

    /**
     * The dashboard's filters, already parsed. A null field means "all". matchNothing is set when
     * a value can't match any row (an owner id that isn't a UUID, an unknown tier or deal side).
     */
    public record Filter(String service, UUID ownerId, Tier tier, DealSide dealSide, String country,
                         boolean matchNothing) {
    }

    /** Accounts that pass the filters, with owner, service and category fetched. */
    public static Specification<Account> accounts(Filter f) {
        return (root, query, cb) -> {
            if (!isCountQuery(query)) {
                root.fetch("owner", JoinType.LEFT);
                root.fetch("businessLineEntity", JoinType.LEFT);
                root.fetch("category", JoinType.LEFT);
            }
            return cb.and(accountPredicates(root, cb, f).toArray(new Predicate[0]));
        };
    }

    /** Contacts whose company passes the filters; the tier filter also applies to the contact. */
    public static Specification<Contact> contacts(Filter f) {
        return (root, query, cb) -> {
            Join<Contact, Account> company = fetchJoin(root, "company", !isCountQuery(query));
            if (!isCountQuery(query)) {
                root.fetch("owner", JoinType.LEFT);
            }
            List<Predicate> where = accountPredicates(company, cb, f);
            if (f.tier() != null) {
                where.add(cb.equal(root.get("tier"), f.tier()));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
    }

    /** Open follow-ups (isDone false or unset) on the contacts that {@link #contacts} returns. */
    public static Specification<FollowUp> openFollowUps(Filter f) {
        return (root, query, cb) -> {
            boolean rows = !isCountQuery(query);
            Join<FollowUp, Contact> contact = fetchJoin(root, "contact", rows);
            Join<Contact, Account> company = fetchJoin(contact, "company", rows);
            if (rows) {
                contact.fetch("owner", JoinType.LEFT);
                root.fetch("owner", JoinType.LEFT);
            }
            List<Predicate> where = accountPredicates(company, cb, f);
            if (f.tier() != null) {
                where.add(cb.equal(contact.get("tier"), f.tier()));
            }
            where.add(cb.or(cb.isNull(root.get("isDone")), cb.isFalse(root.get("isDone"))));
            return cb.and(where.toArray(new Predicate[0]));
        };
    }

    private static List<Predicate> accountPredicates(From<?, Account> account, CriteriaBuilder cb, Filter f) {
        List<Predicate> where = new ArrayList<>();
        if (f.matchNothing()) {
            where.add(cb.disjunction());
            return where;
        }
        if (f.service() != null) {
            // Service only, never the category: the linked service's name, or the legacy
            // business-line text for rows saved before the link existed.
            Join<Account, ?> service = account.join("businessLineEntity", JoinType.LEFT);
            where.add(cb.equal(
                    cb.lower(cb.coalesce(service.<String>get("name"), account.<String>get("businessLine"))),
                    f.service().trim().toLowerCase(Locale.ROOT)));
        }
        if (f.ownerId() != null) {
            where.add(cb.equal(account.get("owner").get("id"), f.ownerId()));
        }
        if (f.tier() != null) {
            where.add(cb.equal(account.get("tier"), f.tier()));
        }
        if (f.dealSide() != null) {
            where.add(cb.equal(account.get("dealSide"), f.dealSide()));
        }
        if (f.country() != null) {
            where.add(equalsIgnoreCase(cb, account.get("country"), f.country()));
        }
        return where;
    }

    /**
     * An inner join that is also a fetch for row queries. Hibernate's fetch is a join too, so the
     * same path can carry the WHERE conditions; count queries may not fetch, so they plain-join.
     */
    @SuppressWarnings("unchecked")
    private static <X, Y> Join<X, Y> fetchJoin(From<?, X> from, String attribute, boolean fetch) {
        if (fetch) {
            return (Join<X, Y>) from.fetch(attribute, JoinType.INNER);
        }
        return from.join(attribute, JoinType.INNER);
    }
}
