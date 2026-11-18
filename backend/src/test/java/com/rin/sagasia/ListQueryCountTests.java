package com.rin.sagasia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.dto.LoginRequest;
import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.FollowUp;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.FollowUpRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The list endpoints used to run several queries per row (counts, next follow-up, lazy
 * relations) and, for the contact follow-up filter, one per contact in the whole table.
 * The number of SQL statements per request must now stay flat as the data grows.
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
class ListQueryCountTests {

    private static final int ROWS = 60;
    private static final long MAX_STATEMENTS = 20;

    @Autowired private WebApplicationContext context;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private AccountRepository accountRepository;
    @Autowired private ContactRepository contactRepository;
    @Autowired private FollowUpRepository followUpRepository;

    private MockMvc mockMvc;
    private String token;
    private String tag;

    @BeforeEach
    void setUp() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        token = objectMapper.readTree(mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("admin@test.com", "Test@123"))))
                .andReturn().getResponse().getContentAsString()).get("accessToken").asText();

        tag = "QC-" + UUID.randomUUID().toString().substring(0, 8);
        for (int i = 0; i < ROWS; i++) {
            Account account = accountRepository.save(Account.builder().name(tag + " Account " + i).build());
            Contact contact = contactRepository.save(Contact.builder().name(tag + " Contact " + i).company(account).build());
            followUpRepository.save(FollowUp.builder().contact(contact).action("Call")
                    .dueDate(LocalDate.now().minusDays(1 + i % 5)).build());
        }
    }

    private long statementsFor(String url) throws Exception {
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        mockMvc.perform(get(url).header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        return stats.getPrepareStatementCount();
    }

    @Test
    void accountListPageUsesAFixedNumberOfQueries() throws Exception {
        assertThat(statementsFor("/api/accounts?q=" + tag + "&size=50")).isLessThanOrEqualTo(MAX_STATEMENTS);
    }

    @Test
    void contactListWithTheFollowUpFilterUsesAFixedNumberOfQueries() throws Exception {
        assertThat(statementsFor("/api/contacts?q=" + tag + "&followUp=OVERDUE&size=50")).isLessThanOrEqualTo(MAX_STATEMENTS);
    }

    @Test
    void followUpListAndCountsUseAFixedNumberOfQueries() throws Exception {
        assertThat(statementsFor("/api/follow-ups?q=" + tag + "&state=overdue&size=50")).isLessThanOrEqualTo(MAX_STATEMENTS);
        assertThat(statementsFor("/api/follow-ups/counts")).isLessThanOrEqualTo(MAX_STATEMENTS);
    }
}
