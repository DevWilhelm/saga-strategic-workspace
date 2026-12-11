package com.rin.sagasia;

import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.service.DashboardService;
import com.rin.sagasia.repository.spec.AccountSpecifications;
import org.flywaydb.core.Flyway;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts the whole app against a real, empty PostgreSQL database: Flyway runs every migration,
 * then Hibernate's validate fails the start if the migrated schema doesn't match the entities.
 * Runs only when SAGASIA_TEST_PG_URL is set (the CI workflow provides a Postgres service).
 */
@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "SAGASIA_TEST_PG_URL", matches = ".+")
class PostgresMigrationTests {

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("SAGASIA_TEST_PG_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("SAGASIA_TEST_PG_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("SAGASIA_TEST_PG_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    private Flyway flyway;

    @Test
    void migrationsBuildASchemaThatMatchesTheEntities() {
        // Reaching this point means the context started, so validate passed.
        assertThat(flyway.info().current()).isNotNull();
        // An empty database runs V1 itself rather than baselining.
        assertThat(flyway.info().applied()[0].getVersion().getVersion()).isEqualTo("1");
        assertThat(flyway.info().applied()[0].getType().name()).isEqualTo("SQL");
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Autowired
    private AccountRepository accountRepository;

    /**
     * H2 accepts SQL that PostgreSQL rejects, such as lower() on a bigint column, so the
     * free-text account search must also run here.
     */
    @Test
    void accountSearchRunsOnPostgres() {
        AccountSpecifications.Filter filter = new AccountSpecifications.Filter(
                "12", null, null, null, null, null, null, null, null, null, null, null);
        assertThat(accountRepository.findAll(AccountSpecifications.matching(filter, Sort.by("name")),
                PageRequest.of(0, 20))).isNotNull();
    }

    @Autowired
    private com.rin.sagasia.repository.LeaveRequestRepository leaveRequestRepository;

    @Autowired
    private com.rin.sagasia.repository.UserRepository userRepository;

    /**
     * V4 replaces V3's status check so leave can wait for final approval. PostgreSQL enforces the check
     * (H2 in the other tests builds its own), so every status is saved here.
     */
    @Test
    void everyLeaveStatusCanBeSavedOnPostgres() {
        com.rin.sagasia.entity.User user = userRepository.findAll().get(0);
        for (com.rin.sagasia.enums.LeaveStatus status : com.rin.sagasia.enums.LeaveStatus.values()) {
            com.rin.sagasia.entity.LeaveRequest saved = leaveRequestRepository.saveAndFlush(
                    com.rin.sagasia.entity.LeaveRequest.builder()
                            .user(user)
                            .leaveType(com.rin.sagasia.enums.LeaveType.PERSONAL)
                            .startDate(java.time.LocalDate.of(2027, 3, 15))
                            .endDate(java.time.LocalDate.of(2027, 3, 15))
                            .workingDays(new java.math.BigDecimal("1.0"))
                            .status(status)
                            .build());
            assertThat(saved.getId()).isNotNull();
            leaveRequestRepository.delete(saved);
        }
    }

    @Autowired
    private DashboardService dashboardService;

    /** The dashboard filters run in SQL now, so every widget's query must run here too. */
    @Test
    void dashboardQueriesRunOnPostgres() {
        String owner = UUID.randomUUID().toString();
        String[][] filters = {
                {null, null, null, null, null},
                {"Financial / M&A", owner, "Tier 1", "Buy-Side", "thailand"},
        };
        for (String[] f : filters) {
            assertThat(dashboardService.getKpis(f[0], f[1], f[2], f[3], f[4])).isNotNull();
            assertThat(dashboardService.getOutreachFunnel(f[0], f[1], f[2], f[3], f[4])).hasSize(4);
            assertThat(dashboardService.getFollowUps(f[0], f[1], f[2], f[3], f[4])).isNotNull();
            assertThat(dashboardService.getCharts(f[0], f[1], f[2], f[3], f[4])).isNotNull();
            assertThat(dashboardService.getPriorityContacts(f[0], f[1], f[2], f[3], f[4])).isNotNull();
            assertThat(dashboardService.getRecentAccounts(f[0], f[1], f[2], f[3], f[4])).isNotNull();
            assertThat(dashboardService.getStaleContacts(f[0], f[1], f[2], f[3], f[4])).isNotNull();
            assertThat(dashboardService.getAccountsByCategory(f[0], f[1], f[2], f[3], f[4])).isNotNull();
            assertThat(dashboardService.getAccountsPerOwner(f[0], f[1], f[2], f[3], f[4])).isNotNull();
        }
        assertThat(dashboardService.getFilterOptions().countries()).isNotNull();
    }
}
