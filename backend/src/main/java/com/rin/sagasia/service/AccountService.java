package com.rin.sagasia.service;

import com.rin.sagasia.dto.*;
import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.Tier;
import com.rin.sagasia.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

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
    void deleteAccount(UUID id);
}
