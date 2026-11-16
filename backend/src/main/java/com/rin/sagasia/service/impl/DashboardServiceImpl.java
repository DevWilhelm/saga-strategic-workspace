package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.dashboard.*;
import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.BusinessLine;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.FollowUp;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.CommonStatus;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.RelationshipStatus;
import com.rin.sagasia.enums.Tier;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.BusinessLineRepository;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.FollowUpRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final AccountRepository accountRepository;
    private final ContactRepository contactRepository;
    private final FollowUpRepository followUpRepository;
    private final UserRepository userRepository;
    private final BusinessLineRepository businessLineRepository;

    @Override
    @Transactional(readOnly = true)
    public DashboardKpisResponse getKpis(String businessLine, String ownerId, String tier, String dealSide, String country) {
        List<Account> accounts = filterAccounts(businessLine, ownerId, tier, dealSide, country);
        List<Contact> contacts = filterContacts(accounts, tier);
        List<FollowUp> followUps = filterFollowUps(contacts);

        long totalAccounts = accounts.size();
        long peopleNamed = contacts.size();
        long meetings = contacts.stream()
                .filter(c -> c.getRelationshipStatus() == RelationshipStatus.HOT)
                .count();

        LocalDate today = LocalDate.now();
        long overdueCount = followUps.stream()
                .filter(f -> f.getDueDate() != null && f.getDueDate().isBefore(today))
                .count();

        return new DashboardKpisResponse(totalAccounts, peopleNamed, meetings, overdueCount);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FunnelStageResponse> getOutreachFunnel(String businessLine, String ownerId, String tier, String dealSide, String country) {
        List<Account> accounts = filterAccounts(businessLine, ownerId, tier, dealSide, country);
        List<Contact> contacts = filterContacts(accounts, tier);

        // Every step is counted from saved data:
        // contacted = a follow-up has a logged contact date; interviewed = contact stage; meetings = HOT.
        Set<UUID> contactedIds = filterFollowUps(contacts).stream()
                .filter(f -> f.getContact() != null && f.getLastContactedDate() != null)
                .map(f -> f.getContact().getId())
                .collect(Collectors.toSet());
        long toContact = contacts.size();
        long contacted = contacts.stream().filter(c -> contactedIds.contains(c.getId())).count();
        long interviewed = contacts.stream().filter(c -> "INTERVIEWED".equalsIgnoreCase(c.getStage())).count();
        long meetings = contacts.stream()
                .filter(c -> c.getRelationshipStatus() == RelationshipStatus.HOT)
                .count();

        return List.of(
                new FunnelStageResponse("TO_CONTACT", "To contact", toContact, toContact > 0 ? 100 : 0),
                new FunnelStageResponse("CONTACTED", "Contacted", contacted, percentOf(contacted, toContact)),
                new FunnelStageResponse("INTERVIEWED", "Interviewed", interviewed, percentOf(interviewed, toContact)),
                new FunnelStageResponse("MEETINGS", "Meetings", meetings, percentOf(meetings, toContact))
        );
    }

    private static int percentOf(long count, long total) {
        return total > 0 ? (int) Math.round((double) count / total * 100) : 0;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DashboardFollowUpResponse> getFollowUps(String businessLine, String ownerId, String tier, String dealSide, String country) {
        List<Account> accounts = filterAccounts(businessLine, ownerId, tier, dealSide, country);
        List<Contact> contacts = filterContacts(accounts, tier);
        List<FollowUp> followUps = filterFollowUps(contacts);
        LocalDate today = LocalDate.now();

        return followUps.stream()
                .map(f -> {
                    Contact contact = f.getContact();
                    Account company = (contact != null) ? contact.getCompany() : null;

                    String statusCategory = "THIS_WEEK";
                    if (f.getDueDate() != null) {
                        if (f.getDueDate().isBefore(today)) {
                            statusCategory = "OVERDUE";
                        } else if (f.getDueDate().isEqual(today)) {
                            statusCategory = "TODAY";
                        }
                    }

                    String ownerIdStr = f.getOwner() != null
                            ? f.getOwner().getId().toString()
                            : (contact != null && contact.getOwner() != null ? contact.getOwner().getId().toString() : "");

                    return new DashboardFollowUpResponse(
                            f.getId().toString(),
                            contact != null ? contact.getId().toString() : "",
                            contact != null ? contact.getName() : "Unknown Contact",
                            company != null ? company.getId().toString() : "",
                            company != null ? company.getName() : "Independent",
                            f.getAction() != null ? f.getAction() : "",
                            f.getDueDate() != null ? f.getDueDate().toString() : "",
                            f.getLastContactedDate() != null ? f.getLastContactedDate().toString() : "",
                            ownerIdStr,
                            statusCategory
                    );
                })
                .sorted(Comparator.comparing(DashboardFollowUpResponse::due_date, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(DashboardFollowUpResponse::contact_name, Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardChartsResponse getCharts(String businessLine, String ownerId, String tier, String dealSide, String country) {
        List<Account> accounts = filterAccounts(businessLine, ownerId, tier, dealSide, country);
        List<Contact> contacts = filterContacts(accounts, tier);

        long hotCount = contacts.stream().filter(c -> c.getRelationshipStatus() == RelationshipStatus.HOT).count();
        long warmCount = contacts.stream().filter(c -> c.getRelationshipStatus() == RelationshipStatus.WARM).count();
        long coldCount = contacts.stream().filter(c -> c.getRelationshipStatus() == RelationshipStatus.COLD).count();

        long t1 = accounts.stream().filter(a -> a.getTier() == Tier.TIER_1).count();
        long t2 = accounts.stream().filter(a -> a.getTier() == Tier.TIER_2).count();
        long t3 = accounts.stream().filter(a -> a.getTier() == Tier.TIER_3).count();

        long buySide = accounts.stream().filter(a -> a.getDealSide() == DealSide.BUY_SIDE).count();
        long sellSide = accounts.stream().filter(a -> a.getDealSide() == DealSide.SELL_SIDE).count();

        List<RelationshipTemperatureMetric> tempMetrics = List.of(
                new RelationshipTemperatureMetric("HOT", hotCount),
                new RelationshipTemperatureMetric("WARM", warmCount),
                new RelationshipTemperatureMetric("COLD", coldCount)
        );

        List<TierDistributionMetric> tierMetrics = List.of(
                new TierDistributionMetric("Tier 1", t1),
                new TierDistributionMetric("Tier 2", t2),
                new TierDistributionMetric("Tier 3", t3)
        );

        List<DealSideDistributionMetric> dealSideMetrics = List.of(
                new DealSideDistributionMetric("Buy-Side", buySide),
                new DealSideDistributionMetric("Sell-Side", sellSide)
        );

        return new DashboardChartsResponse(tempMetrics, tierMetrics, dealSideMetrics);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PriorityContactResponse> getPriorityContacts(String businessLine, String ownerId, String tier, String dealSide, String country) {
        List<Account> accounts = filterAccounts(businessLine, ownerId, tier, dealSide, country);
        List<Contact> contacts = filterContacts(accounts, tier);
        List<FollowUp> allFollowUps = filterFollowUps(contacts);
        LocalDate today = LocalDate.now();

        // Map contact to most urgent follow-up
        Map<UUID, FollowUp> mostUrgentFollowUp = new HashMap<>();
        for (FollowUp f : allFollowUps) {
            if (f.getContact() == null) continue;
            UUID contactId = f.getContact().getId();
            FollowUp existing = mostUrgentFollowUp.get(contactId);
            if (existing == null) {
                mostUrgentFollowUp.put(contactId, f);
            } else {
                int rankNew = getFollowUpUrgencyRank(f, today);
                int rankExisting = getFollowUpUrgencyRank(existing, today);
                if (rankNew > rankExisting) {
                    mostUrgentFollowUp.put(contactId, f);
                } else if (rankNew == rankExisting && f.getDueDate() != null && existing.getDueDate() != null
                        && f.getDueDate().isBefore(existing.getDueDate())) {
                    mostUrgentFollowUp.put(contactId, f);
                }
            }
        }

        return contacts.stream()
                .filter(c -> c.getTier() == Tier.TIER_1 && (c.getIsClosed() == null || !c.getIsClosed()))
                .sorted((a, b) -> {
                    FollowUp fA = mostUrgentFollowUp.get(a.getId());
                    FollowUp fB = mostUrgentFollowUp.get(b.getId());

                    int scoreA = getPriorityScore(a, fA, today);
                    int scoreB = getPriorityScore(b, fB, today);

                    if (scoreB != scoreA) {
                        return Integer.compare(scoreB, scoreA);
                    }

                    if (fA != null && fB != null && fA.getDueDate() != null && fB.getDueDate() != null) {
                        int comp = fA.getDueDate().compareTo(fB.getDueDate());
                        if (comp != 0) return comp;
                    }

                    return a.getName().compareToIgnoreCase(b.getName());
                })
                .limit(8)
                .map(c -> new PriorityContactResponse(
                        c.getId().toString(),
                        c.getName(),
                        c.getCompany() != null ? c.getCompany().getId().toString() : "",
                        c.getTier() != null ? c.getTier().name() : "TIER_1",
                        c.getRelationshipStatus() != null ? c.getRelationshipStatus().name() : "WARM",
                        c.getNextStep() != null ? c.getNextStep() : "",
                        Boolean.TRUE.equals(c.getIsClosed()),
                        c.getTargetRole() != null ? c.getTargetRole() : "",
                        c.getEmail() != null ? c.getEmail() : "",
                        c.getCompany() != null ? c.getCompany().getName() : "Independent"
                ))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecentAccountResponse> getRecentAccounts(String businessLine, String ownerId, String tier, String dealSide, String country) {
        List<Account> accounts = filterAccounts(businessLine, ownerId, tier, dealSide, country);

        return accounts.stream()
                .sorted((a, b) -> {
                    if (a.getUpdatedAt() != null && b.getUpdatedAt() != null) {
                        return b.getUpdatedAt().compareTo(a.getUpdatedAt());
                    }
                    if (a.getUpdatedDate() != null && b.getUpdatedDate() != null) {
                        return b.getUpdatedDate().compareTo(a.getUpdatedDate());
                    }
                    return 0;
                })
                .limit(8)
                .map(a -> {
                    String categoryStr = (a.getCategory() != null)
                            ? a.getCategory().getName()
                            : (a.getBusinessLine() != null ? a.getBusinessLine() : "General");

                    String updatedAtStr = (a.getUpdatedAt() != null)
                            ? a.getUpdatedAt().toString()
                            : (a.getUpdatedDate() != null ? a.getUpdatedDate().toString() : "");

                    return new RecentAccountResponse(
                            a.getId().toString(),
                            a.getName(),
                            a.getCountry() != null ? a.getCountry() : "",
                            a.getTier() != null ? a.getTier().name() : "TIER_2",
                            a.getDealSide() != null ? a.getDealSide().name() : null,
                            a.getOwner() != null ? a.getOwner().getId().toString() : "",
                            a.getOwner() != null ? a.getOwner().getName() : "Unassigned",
                            categoryStr,
                            updatedAtStr
                    );
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardFilterOptionsResponse getFilterOptions() {
        // The Service filter: the active services (business lines), never categories.
        Set<String> businessLinesSet = new LinkedHashSet<>();
        businessLinesSet.add(ALL_SERVICES);
        activeServiceNames().forEach(businessLinesSet::add);

        List<OwnerOptionResponse> owners = userRepository.findAll().stream()
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .sorted(Comparator.comparing(User::getName))
                .map(u -> new OwnerOptionResponse(u.getId().toString(), u.getName()))
                .collect(Collectors.toList());

        List<String> tiers = List.of("TIER_1", "TIER_2", "TIER_3");
        List<String> dealSides = List.of("BUY_SIDE", "SELL_SIDE");

        List<String> countries = accountRepository.findAll().stream()
                .map(Account::getCountry)
                .filter(c -> c != null && !c.isBlank())
                .distinct()
                .sorted()
                .collect(Collectors.toList());

        return new DashboardFilterOptionsResponse(
                new ArrayList<>(businessLinesSet),
                owners,
                tiers,
                dealSides,
                countries
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<StaleContactResponse> getStaleContacts(String businessLine, String ownerId, String tier, String dealSide, String country) {
        List<Account> accounts = filterAccounts(businessLine, ownerId, tier, dealSide, country);
        List<Contact> contacts = filterContacts(accounts, tier);
        List<FollowUp> allFollowUps = filterFollowUps(contacts);
        LocalDate today = LocalDate.now();

        Map<UUID, List<FollowUp>> contactFollowUpsMap = allFollowUps.stream()
                .filter(f -> f.getContact() != null)
                .collect(Collectors.groupingBy(f -> f.getContact().getId()));

        List<StaleContactResponse> staleList = new ArrayList<>();
        for (Contact c : contacts) {
            List<FollowUp> cFollowUps = contactFollowUpsMap.get(c.getId());
            if (cFollowUps == null || cFollowUps.isEmpty()) {
                // Never contacted: count the real days since the contact was added.
                LocalDate added = c.getCreatedDate() != null ? c.getCreatedDate()
                        : (c.getCreatedAt() != null ? LocalDate.ofInstant(c.getCreatedAt(), java.time.ZoneId.systemDefault()) : null);
                if (added == null) {
                    continue;
                }
                long daysSince = Math.max(0, ChronoUnit.DAYS.between(added, today));
                LocalDate lastContactDate = added;

                staleList.add(new StaleContactResponse(
                        c.getId().toString(),
                        c.getName(),
                        c.getCompany() != null ? c.getCompany().getId().toString() : "",
                        c.getCompany() != null ? c.getCompany().getName() : "Independent",
                        lastContactDate.toString(),
                        daysSince,
                        "NO_FOLLOW_UP"
                ));
            } else {
                LocalDate latestDate = cFollowUps.stream()
                        .map(f -> f.getLastContactedDate() != null ? f.getLastContactedDate() : f.getDueDate())
                        .filter(Objects::nonNull)
                        .max(Comparator.naturalOrder())
                        .orElse(null);

                if (latestDate != null) {
                    long diffDays = ChronoUnit.DAYS.between(latestDate, today);
                    if (diffDays > 30) {
                        staleList.add(new StaleContactResponse(
                                c.getId().toString(),
                                c.getName(),
                                c.getCompany() != null ? c.getCompany().getId().toString() : "",
                                c.getCompany() != null ? c.getCompany().getName() : "Independent",
                                latestDate.toString(),
                                diffDays,
                                "OVER_30_DAYS"
                        ));
                    }
                }
            }
        }

        return staleList.stream()
                .sorted(Comparator.comparing(StaleContactResponse::days_since_contact).reversed())
                .limit(8)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryDistributionResponse> getAccountsByCategory(String businessLine, String ownerId, String tier, String dealSide, String country) {
        List<Account> accounts = filterAccounts(businessLine, ownerId, tier, dealSide, country);

        // "Accounts by Service": one bar per active service, zero included. The response keeps its
        // "category" field name because the frontend reads it, but each value is a service name.
        Map<String, Long> countMap = new LinkedHashMap<>();
        activeServiceNames().forEach(name -> countMap.put(name, 0L));

        for (Account a : accounts) {
            String service = serviceName(a);
            if (service != null && countMap.containsKey(service)) {
                countMap.merge(service, 1L, Long::sum);
            }
        }

        return countMap.entrySet().stream()
                .map(e -> new CategoryDistributionResponse(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<OwnerWorkloadResponse> getAccountsPerOwner(String businessLine, String ownerId, String tier, String dealSide, String country) {
        List<Account> accounts = filterAccounts(businessLine, ownerId, tier, dealSide, country);
        List<Contact> contacts = filterContacts(accounts, tier);
        List<FollowUp> followUps = filterFollowUps(contacts);
        LocalDate today = LocalDate.now();

        List<User> ownersInScope;
        if (ownerId != null && !ownerId.isBlank() && !"ALL".equalsIgnoreCase(ownerId)) {
            try {
                UUID ownerUuid = UUID.fromString(ownerId);
                ownersInScope = userRepository.findById(ownerUuid).map(List::of).orElseGet(List::of);
            } catch (Exception e) {
                ownersInScope = Collections.emptyList();
            }
        } else {
            ownersInScope = userRepository.findAll().stream()
                    .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                    .sorted(Comparator.comparing(User::getName))
                    .collect(Collectors.toList());
        }

        return ownersInScope.stream()
                .map(owner -> {
                    long accountCount = accounts.stream()
                            .filter(a -> a.getOwner() != null && a.getOwner().getId().equals(owner.getId()))
                            .count();

                    long overdueCount = followUps.stream()
                            .filter(f -> f.getDueDate() != null && f.getDueDate().isBefore(today))
                            .filter(f -> (f.getOwner() != null && f.getOwner().getId().equals(owner.getId()))
                                    || (f.getContact() != null && f.getContact().getOwner() != null && f.getContact().getOwner().getId().equals(owner.getId())))
                            .count();

                    return new OwnerWorkloadResponse(
                            owner.getId().toString(),
                            owner.getName(),
                            accountCount,
                            overdueCount
                    );
                })
                .collect(Collectors.toList());
    }

    /** The Service filter's "everything" value; "ALL" and the old "All lines" still mean the same. */
    static final String ALL_SERVICES = "All services";

    private static boolean isServiceFilter(String businessLine) {
        return businessLine != null && !businessLine.isBlank()
                && !"ALL".equalsIgnoreCase(businessLine.trim())
                && !ALL_SERVICES.equalsIgnoreCase(businessLine.trim())
                && !"All lines".equalsIgnoreCase(businessLine.trim());
    }

    /** An account's service: its business line, or the legacy name column for rows saved before the link. */
    private static String serviceName(Account a) {
        if (a.getBusinessLineEntity() != null && a.getBusinessLineEntity().getName() != null) {
            return a.getBusinessLineEntity().getName();
        }
        return a.getBusinessLine() != null && !a.getBusinessLine().isBlank() ? a.getBusinessLine() : null;
    }

    /** Active services by name, the same list and order as the Services page. */
    private List<String> activeServiceNames() {
        return businessLineRepository.findByStatusOrderByNameAsc(CommonStatus.ACTIVE).stream()
                .map(BusinessLine::getName)
                .filter(Objects::nonNull)
                .toList();
    }

    private List<Account> filterAccounts(String businessLine, String ownerId, String tier, String dealSide, String country) {
        return accountRepository.findAll().stream()
                .filter(a -> {
                    if (isServiceFilter(businessLine)) {
                        // Service only: a category with the same name as a service must not match.
                        String service = serviceName(a);
                        if (service == null || !service.equalsIgnoreCase(businessLine.trim())) return false;
                    }
                    if (ownerId != null && !ownerId.isBlank() && !"ALL".equalsIgnoreCase(ownerId)) {
                        if (a.getOwner() == null || !a.getOwner().getId().toString().equalsIgnoreCase(ownerId)) {
                            return false;
                        }
                    }
                    if (tier != null && !tier.isBlank() && !"ALL".equalsIgnoreCase(tier)) {
                        if (a.getTier() == null) return false;
                        String t = a.getTier().name();
                        if (!t.equalsIgnoreCase(tier) && !t.replace("_", " ").equalsIgnoreCase(tier)) {
                            return false;
                        }
                    }
                    if (dealSide != null && !dealSide.isBlank() && !"ALL".equalsIgnoreCase(dealSide)) {
                        if (a.getDealSide() == null) return false;
                        String ds = a.getDealSide().name();
                        if (!ds.equalsIgnoreCase(dealSide) && !ds.replace("_", "-").equalsIgnoreCase(dealSide) && !ds.replace("_", " ").equalsIgnoreCase(dealSide)) {
                            return false;
                        }
                    }
                    if (country != null && !country.isBlank() && !"ALL".equalsIgnoreCase(country)) {
                        if (a.getCountry() == null || !a.getCountry().equalsIgnoreCase(country)) {
                            return false;
                        }
                    }
                    return true;
                })
                .collect(Collectors.toList());
    }

    private List<Contact> filterContacts(List<Account> filteredAccounts, String tierParam) {
        Set<UUID> allowedAccountIds = filteredAccounts.stream()
                .map(Account::getId)
                .collect(Collectors.toSet());

        return contactRepository.findAll().stream()
                .filter(c -> c.getCompany() != null && allowedAccountIds.contains(c.getCompany().getId()))
                .filter(c -> {
                    if (tierParam != null && !tierParam.isBlank() && !"ALL".equalsIgnoreCase(tierParam)) {
                        if (c.getTier() == null) return false;
                        String t = c.getTier().name();
                        return t.equalsIgnoreCase(tierParam) || t.replace("_", " ").equalsIgnoreCase(tierParam);
                    }
                    return true;
                })
                .collect(Collectors.toList());
    }

    private List<FollowUp> filterFollowUps(List<Contact> filteredContacts) {
        Set<UUID> allowedContactIds = filteredContacts.stream()
                .map(Contact::getId)
                .collect(Collectors.toSet());

        return followUpRepository.findAll().stream()
                .filter(f -> f.getContact() != null && allowedContactIds.contains(f.getContact().getId()))
                .filter(f -> !Boolean.TRUE.equals(f.getIsDone()))
                .collect(Collectors.toList());
    }

    private int getFollowUpUrgencyRank(FollowUp f, LocalDate today) {
        if (f.getDueDate() == null) return 1;
        if (f.getDueDate().isBefore(today)) return 3; // OVERDUE
        if (f.getDueDate().isEqual(today)) return 2;  // TODAY
        return 1;                                     // THIS_WEEK or later
    }

    private int getPriorityScore(Contact c, FollowUp f, LocalDate today) {
        int urgencyScore;
        if (f != null && f.getDueDate() != null) {
            if (f.getDueDate().isBefore(today)) {
                urgencyScore = 1000;
            } else if (f.getDueDate().isEqual(today)) {
                urgencyScore = 800;
            } else {
                urgencyScore = 600;
            }
        } else {
            urgencyScore = 200;
        }

        int statusScore = 0;
        if (c.getRelationshipStatus() == RelationshipStatus.HOT) statusScore = 30;
        else if (c.getRelationshipStatus() == RelationshipStatus.WARM) statusScore = 20;
        else if (c.getRelationshipStatus() == RelationshipStatus.COLD) statusScore = 10;

        return urgencyScore + statusScore;
    }
}

