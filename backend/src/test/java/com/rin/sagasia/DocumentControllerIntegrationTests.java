package com.rin.sagasia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.repository.CompanyDocumentRepository;
import com.rin.sagasia.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * The Documents module (SPEC.md, section 11). Ana and Ben are CRM Members, Lou is leave-only, Sam a Super Admin.
 */
@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext
class DocumentControllerIntegrationTests {

    static final String PASSWORD = "Docs@12345";

    @Autowired WebApplicationContext context;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired CompanyDocumentRepository documentRepository;
    @Autowired PasswordEncoder passwordEncoder;

    MockMvc mockMvc;
    User ana, ben, lou, sam;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        documentRepository.deleteAll();
        ana = person("ana.docs@example.com", "Ana Writer", Role.MEMBER, true);
        ben = person("ben.docs@example.com", "Ben Reader", Role.MEMBER, true);
        lou = person("lou.docs@example.com", "Lou LeaveOnly", Role.MEMBER, false);
        sam = person("sam.docs@example.com", "Sam Super", Role.SUPER_ADMIN, true);
    }

    private User person(String email, String name, Role role, boolean crm) {
        User u = userRepository.findByEmail(email).orElseGet(User::new);
        u.setEmail(email);
        u.setName(name);
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setPassword(passwordEncoder.encode(PASSWORD));
        u.setCrmAccess(crm);
        return userRepository.save(u);
    }

    private String token(User user) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("identifier", user.getEmail(), "password", PASSWORD))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + objectMapper.readTree(body).get("accessToken").asText();
    }

    private static MockMultipartFile file(String name, String content) {
        return new MockMultipartFile("file", name, "application/octet-stream", content.getBytes(StandardCharsets.UTF_8));
    }

    private ResultActions upload(User who, MockMultipartFile f, String... params) throws Exception {
        MockMultipartHttpServletRequestBuilder req = multipart("/api/documents").file(f);
        for (int i = 0; i < params.length; i += 2) {
            req.param(params[i], params[i + 1]);
        }
        return mockMvc.perform(req.header("Authorization", token(who)));
    }

    private String uploadId(User who, MockMultipartFile f, String... params) throws Exception {
        String body = upload(who, f, params).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asText();
    }

    @Test
    void anyoneCanUploadSearchPreviewAndDownload() throws Exception {
        upload(ana, file("Leave Policy 2027.pdf", "PDF-1"),
                "project", "Internal policies", "tags", "policy", "tags", "HR", "description", "How leave works")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Leave Policy 2027"))   // title defaults to the file name
                .andExpect(jsonPath("$.fileType").value("PDF"))
                .andExpect(jsonPath("$.tags", contains("policy", "HR")))
                .andExpect(jsonPath("$.visibility").value("EVERYONE"))
                .andExpect(jsonPath("$.uploadedByName").value("Ana Writer"))
                .andExpect(jsonPath("$.canEdit").value(true))
                .andExpect(jsonPath("$.previewable").value(true));

        String t = token(ben);
        for (String q : new String[]{"leave policy", "how leave", "internal pol", "hr", "ana writer", "2027.pdf"}) {
            mockMvc.perform(get("/api/documents").param("q", q).header("Authorization", t))
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].canEdit").value(false));
        }
        String id = objectMapper.readTree(mockMvc.perform(get("/api/documents").header("Authorization", t))
                .andReturn().getResponse().getContentAsString()).get("content").get(0).get("id").asText();
        mockMvc.perform(get("/api/documents/" + id + "/download").header("Authorization", t))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", startsWith("attachment")))
                .andExpect(content().string("PDF-1"));
        mockMvc.perform(get("/api/documents/" + id + "/view").header("Authorization", t))
                .andExpect(header().string("Content-Disposition", startsWith("inline")))
                .andExpect(header().string("Content-Type", "application/pdf"));
    }

    @Test
    void viewNeverUsesTheContentTypeTheUploaderSent() throws Exception {
        // A crafted upload: an image name with an HTML body and a "text/html" type must not open as a page on this site.
        String id = uploadId(ana, new MockMultipartFile("file", "photo.png", "text/html", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8)));
        mockMvc.perform(get("/api/documents/" + id + "/view").header("Authorization", token(ben)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("Content-Security-Policy", containsString("sandbox")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mockMvc.perform(get("/api/documents/" + id + "/download").header("Authorization", token(ben)))
                .andExpect(header().string("Content-Type", "application/octet-stream"))
                .andExpect(header().string("Content-Disposition", startsWith("attachment")));
    }

    @Test
    void filtersAndSortingNarrowTheList() throws Exception {
        uploadId(ana, file("budget.xlsx", "X"), "project", "Alpha", "tags", "finance");
        uploadId(ana, file("plan.docx", "W"), "project", "Beta", "tags", "finance-team");
        uploadId(ben, file("photo.png", "P"), "project", "alpha");
        String t = token(ben);
        mockMvc.perform(get("/api/documents?project=ALPHA").header("Authorization", t)).andExpect(jsonPath("$.totalElements").value(2));
        // A tag matches whole tags only: "finance" is not "finance-team".
        mockMvc.perform(get("/api/documents?tag=finance").header("Authorization", t))
                .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].fileName").value("budget.xlsx"));
        mockMvc.perform(get("/api/documents?type=IMAGE").header("Authorization", t))
                .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].previewable").value(true));
        mockMvc.perform(get("/api/documents?mine=true").header("Authorization", t)).andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/documents?uploadedBy=" + ana.getId()).header("Authorization", t)).andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get("/api/documents?sort=title,asc").header("Authorization", t))
                .andExpect(jsonPath("$.content[*].title", contains("budget", "photo", "plan")));
        mockMvc.perform(get("/api/documents").header("Authorization", t))   // newest first
                .andExpect(jsonPath("$.content[0].title").value("photo"));
        mockMvc.perform(get("/api/documents/projects").header("Authorization", t)).andExpect(jsonPath("$", contains("Alpha", "Beta")));
        mockMvc.perform(get("/api/documents/tags").header("Authorization", t)).andExpect(jsonPath("$", contains("finance", "finance-team")));
    }

    @Test
    void onlyMeDocumentsAreHiddenFromOthers() throws Exception {
        String id = uploadId(ana, file("my notes.txt", "secret"), "visibility", "ONLY_ME", "project", "Private project");
        mockMvc.perform(get("/api/documents").header("Authorization", token(ben))).andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/documents/projects").header("Authorization", token(ben))).andExpect(jsonPath("$", empty()));
        mockMvc.perform(get("/api/documents/" + id + "/download").header("Authorization", token(ben)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Document not found."));
        mockMvc.perform(get("/api/documents").header("Authorization", token(ana))).andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/documents").header("Authorization", token(sam))).andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/documents/" + id + "/download").header("Authorization", token(sam))).andExpect(status().isOk());
    }

    @Test
    void onlyTheUploaderOrASuperAdminChangesADocument() throws Exception {
        String id = uploadId(ana, file("report.pdf", "R1"));
        String change = "{\"title\":\"Q1 report\",\"project\":\"Reports\",\"tags\":[\"quarterly\"],\"visibility\":\"ONLY_ME\"}";
        mockMvc.perform(patch("/api/documents/" + id).header("Authorization", token(ben))
                .contentType(MediaType.APPLICATION_JSON).content(change)).andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/documents/" + id).header("Authorization", token(ana))
                        .contentType(MediaType.APPLICATION_JSON).content(change))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Q1 report"))
                .andExpect(jsonPath("$.tags", contains("quarterly")))
                .andExpect(jsonPath("$.visibility").value("ONLY_ME"));
        mockMvc.perform(patch("/api/documents/" + id).header("Authorization", token(sam))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"visibility\":\"EVERYONE\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/documents/" + id).header("Authorization", token(ben))).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/documents/" + id).header("Authorization", token(ana))).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/documents/" + id + "/download").header("Authorization", token(ana))).andExpect(status().isNotFound());
    }

    @Test
    void replacingTheFileKeepsTheDetails() throws Exception {
        String id = uploadId(ana, file("contract.pdf", "v1"), "project", "Deals", "tags", "legal");
        MockMultipartHttpServletRequestBuilder replace = multipart(HttpMethod.PUT, "/api/documents/" + id + "/file");
        mockMvc.perform(replace.file(file("contract-v2.docx", "v2")).header("Authorization", token(ben))).andExpect(status().isForbidden());
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/documents/" + id + "/file").file(file("contract-v2.docx", "v2"))
                        .header("Authorization", token(ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("contract"))
                .andExpect(jsonPath("$.project").value("Deals"))
                .andExpect(jsonPath("$.fileName").value("contract-v2.docx"))
                .andExpect(jsonPath("$.fileType").value("WORD"));
        mockMvc.perform(get("/api/documents/" + id + "/download").header("Authorization", token(ben)))
                .andExpect(content().string("v2"));
    }

    @Test
    void unsupportedFilesAndBadDetailsAreRefused() throws Exception {
        upload(ana, file("installer.exe", "MZ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", startsWith("This file type isn't allowed.")));
        upload(ana, file("page.html", "<script>")).andExpect(status().isBadRequest());
        upload(ana, new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Choose a file to upload."));
        upload(ana, file("a.pdf", "x"), "title", "T".repeat(201)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("title"));
    }

    @Test
    void leaveOnlyUsersCanUseDocuments() throws Exception {
        String id = uploadId(lou, file("handover.pdf", "H"));
        mockMvc.perform(get("/api/documents").header("Authorization", token(lou))).andExpect(status().isOk());
        mockMvc.perform(get("/api/documents/" + id + "/view").header("Authorization", token(lou))).andExpect(status().isOk());
        mockMvc.perform(get("/api/documents").header("Authorization", token(ana)))
                .andExpect(jsonPath("$.content[0].uploadedByName").value("Lou LeaveOnly"));
    }

    @Test
    void onlySuperAdminsSeeTheSpaceUsed() throws Exception {
        uploadId(ana, file("one.pdf", "12345"));
        mockMvc.perform(get("/api/documents/storage").header("Authorization", token(ana))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/documents/storage").header("Authorization", token(sam)))
                .andExpect(jsonPath("$.documents").value(1)).andExpect(jsonPath("$.totalBytes").value(5));
    }
}
