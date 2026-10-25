package com.rin.sagasia.service;

import com.rin.sagasia.dto.AccountResponse;
import com.rin.sagasia.dto.CreateAccountRequest;
import com.rin.sagasia.dto.UpdateAccountRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface AccountService {
    AccountResponse createAccount(CreateAccountRequest request);
    Page<AccountResponse> getAllAccounts(Pageable pageable);
    List<AccountResponse> getAccountsByOwner(UUID ownerId);
    AccountResponse getAccountById(UUID id);
    AccountResponse updateAccount(UUID id, UpdateAccountRequest request);
    void deleteAccount(UUID id);
}

