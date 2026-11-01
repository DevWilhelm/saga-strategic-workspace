package com.rin.sagasia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rin.sagasia.dto.FileResponse;
import com.rin.sagasia.dto.LoginRequest;
import com.rin.sagasia.dto.UpdateFileNameRequest;
import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.ContactRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FileControllerIntegrationTests {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private ContactRepository contactRepository;

    private static String adminToken;
    private static UUID uploadedFileId;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    private String getAdminToken() throws Exception {
        if (adminToken == null) {
            LoginRequest loginRequest = new LoginRequest("admin@test.com", "Test@123");
            MvcResult result = mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(loginRequest)))
                    .andExpect(status().isOk())
                    .andReturn();

            String responseBody = result.getResponse().getContentAsString();
            adminToken = objectMapper.readTree(responseBody).get("accessToken").asText();
        }
        return adminToken;
    }

    @Test
    @Order(1)
    void uploadFile_authenticated_bindsToCurrentUser() throws Exception {
        String token = getAdminToken();

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "Research Vol 02.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                "Sample PDF content for testing".getBytes()
        );

        MvcResult result = mockMvc.perform(multipart("/api/files/upload")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.fileName").value("Research Vol 02.pdf"))
                .andExpect(jsonPath("$.fileUrl").isNotEmpty())
                .andExpect(jsonPath("$.downloadUrl").isNotEmpty())
                .andExpect(jsonPath("$.userId").isNotEmpty())
                .andExpect(jsonPath("$.uploadedBy").isNotEmpty())
                .andExpect(jsonPath("$.uploadedByEmail").value("admin@test.com"))
                .andReturn();

        FileResponse response = objectMapper.readValue(result.getResponse().getContentAsString(), FileResponse.class);
        uploadedFileId = response.id();
        assertThat(uploadedFileId).isNotNull();
        assertThat(response.fileUrl()).contains(uploadedFileId.toString());
        assertThat(response.downloadUrl()).contains(uploadedFileId.toString());
    }

    @Test
    @Order(2)
    void uploadFile_unauthenticated_returns401() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "hello".getBytes()
        );

        mockMvc.perform(multipart("/api/files/upload")
                        .file(file))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(3)
    void getAllFiles_returnsPaginatedList() throws Exception {
        String token = getAdminToken();

        mockMvc.perform(get("/api/files")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].fileName").value("Research Vol 02.pdf"))
                .andExpect(jsonPath("$.totalElements").isNumber());
    }

    @Test
    @Order(4)
    void getMyFiles_returnsUserFiles() throws Exception {
        String token = getAdminToken();

        mockMvc.perform(get("/api/files/my")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].fileName").value("Research Vol 02.pdf"));
    }

    @Test
    @Order(5)
    void getFileById_returnsMetadata() throws Exception {
        String token = getAdminToken();

        mockMvc.perform(get("/api/files/" + uploadedFileId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(uploadedFileId.toString()))
                .andExpect(jsonPath("$.fileName").value("Research Vol 02.pdf"))
                .andExpect(jsonPath("$.contentType").value(MediaType.APPLICATION_PDF_VALUE));
    }

    @Test
    @Order(6)
    void downloadFile_returnsAttachmentBytes() throws Exception {
        mockMvc.perform(get("/api/files/" + uploadedFileId + "/download"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(content().bytes("Sample PDF content for testing".getBytes()));
    }

    @Test
    @Order(7)
    void viewFile_returnsInlineBytes() throws Exception {
        mockMvc.perform(get("/api/files/" + uploadedFileId + "/view"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, org.hamcrest.Matchers.containsString("inline")))
                .andExpect(content().bytes("Sample PDF content for testing".getBytes()));
    }

    @Test
    @Order(8)
    void renameFile_updatesFileName() throws Exception {
        String token = getAdminToken();
        UpdateFileNameRequest request = new UpdateFileNameRequest("Research Vol 02 Final.pdf");

        mockMvc.perform(patch("/api/files/" + uploadedFileId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileName").value("Research Vol 02 Final.pdf"));
    }

    @Test
    @Order(9)
    void uploadMultipleFiles_uploadsBatch() throws Exception {
        String token = getAdminToken();

        MockMultipartFile file1 = new MockMultipartFile("files", "doc1.txt", MediaType.TEXT_PLAIN_VALUE, "doc1".getBytes());
        MockMultipartFile file2 = new MockMultipartFile("files", "doc2.txt", MediaType.TEXT_PLAIN_VALUE, "doc2".getBytes());

        mockMvc.perform(multipart("/api/files/upload-multiple")
                        .file(file1)
                        .file(file2)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @Order(10)
    void deleteFile_removesFile() throws Exception {
        String token = getAdminToken();

        mockMvc.perform(delete("/api/files/" + uploadedFileId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Verify it is gone
        mockMvc.perform(get("/api/files/" + uploadedFileId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    @Order(11)
    void uploadFile_withAccountAndContact_bindsSuccessfully() throws Exception {
        String token = getAdminToken();

        Account testAccount = accountRepository.save(Account.builder()
                .name("Test Strategic Partner Ltd")
                .build());

        Contact testContact = contactRepository.save(Contact.builder()
                .name("Jane Partner")
                .company(testAccount)
                .build());

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "Contract_Agreement.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                "Sample Agreement text".getBytes()
        );

        MvcResult result = mockMvc.perform(multipart("/api/files/upload")
                        .file(file)
                        .param("accountId", testAccount.getId().toString())
                        .param("contactId", testContact.getId().toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.fileName").value("Contract_Agreement.pdf"))
                .andExpect(jsonPath("$.accountId").value(testAccount.getId().toString()))
                .andExpect(jsonPath("$.accountName").value("Test Strategic Partner Ltd"))
                .andExpect(jsonPath("$.contactId").value(testContact.getId().toString()))
                .andExpect(jsonPath("$.contactName").value("Jane Partner"))
                .andReturn();

        FileResponse fileResp = objectMapper.readValue(result.getResponse().getContentAsString(), FileResponse.class);
        mockMvc.perform(delete("/api/files/" + fileResp.id())
                .header("Authorization", "Bearer " + token));
        contactRepository.delete(testContact);
        accountRepository.delete(testAccount);
    }
}
