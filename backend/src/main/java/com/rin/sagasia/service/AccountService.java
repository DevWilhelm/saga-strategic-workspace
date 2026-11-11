package com.rin.sagasia.service;

import com.rin.sagasia.dto.AccountContactResponse;
import com.rin.sagasia.dto.AccountDealResponse;
import com.rin.sagasia.dto.AccountImportPayload;
import com.rin.sagasia.dto.AccountImportResponse;
import com.rin.sagasia.dto.AccountLookupsResponse;
import com.rin.sagasia.dto.AccountNoteResponse;
import com.rin.sagasia.dto.AccountResponse;
import com.rin.sagasia.dto.CreateAccountRequest;
import com.rin.sagasia.dto.UpdateAccountRequest;
import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.Tier;
import com.rin.sagasia.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface AccountService {
    AccountResponse createAccount(CreateAccountRequest request);
    Page<AccountResponse> getAllAccounts(Pageable pageable);
    Page<AccountResponse> getAllAccounts(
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
            AccountStatus status,
            Pageable pageable);
    List<AccountResponse> getAccountsByOwner(UUID ownerId);
    AccountResponse getAccountById(UUID id);
    AccountLookupsResponse getAccountLookups(UserPrincipal principal);
    List<AccountContactResponse> getAccountContacts(UUID accountId);
    List<AccountNoteResponse> getAccountNotes(UUID accountId);
    AccountNoteResponse addAccountNote(UUID accountId, String text, UserPrincipal principal);
    List<AccountDealResponse> getAccountDeals(UUID accountId);
    AccountResponse updateAccount(UUID id, UpdateAccountRequest request);
    void deleteAccount(UUID id, UserPrincipal principal);
    default void deleteAccount(UUID id) {
        deleteAccount(id, null);
    }
    AccountImportResponse importAccounts(AccountImportPayload payload, UserPrincipal principal);
    AccountImportResponse importAccountsFile(MultipartFile file, String mode, String duplicatePolicy, UserPrincipal principal);
    byte[] exportAccounts(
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
            AccountStatus status,
            String sort,
            String format,
            UserPrincipal principal
    );
}
