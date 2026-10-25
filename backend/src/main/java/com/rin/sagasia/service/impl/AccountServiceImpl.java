package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.AccountResponse;
import com.rin.sagasia.dto.CreateAccountRequest;
import com.rin.sagasia.dto.UpdateAccountRequest;
import com.rin.sagasia.entity.*;
import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.*;
import com.rin.sagasia.service.AccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AccountServiceImpl implements AccountService {

    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final SubCategoryRepository subCategoryRepository;
    private final ServiceRepository serviceRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public AccountResponse createAccount(CreateAccountRequest request) {
        Account account = Account.builder()
                .name(request.name().trim())
                .businessLine(request.businessLine())
                .country(request.country())
                .websiteUrl(request.websiteUrl())
                .tier(request.tier())
                .status(request.status() != null ? request.status() : AccountStatus.TBD)
                .dealSide(request.dealSide())
                .sourceRef(request.sourceRef())
                .contactMapping(request.contactMapping())
                .fundInfo(request.fundInfo())
                .note(request.note())
                .createdDate(request.createdDate() != null ? request.createdDate() : LocalDate.now())
                .updatedDate(request.updatedDate() != null ? request.updatedDate() : LocalDate.now())
                .build();

        if (request.categoryId() != null) {
            Category category = categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + request.categoryId()));
            account.setCategory(category);
        }

        if (request.subCategoryId() != null) {
            SubCategory subCategory = subCategoryRepository.findById(request.subCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("SubCategory not found with id: " + request.subCategoryId()));
            account.setSubCategory(subCategory);
        }

        if (request.serviceId() != null) {
            com.rin.sagasia.entity.Service service = serviceRepository.findById(request.serviceId())
                    .orElseThrow(() -> new ResourceNotFoundException("Service not found with id: " + request.serviceId()));
            account.setService(service);
        }

        if (request.ownerId() != null) {
            User owner = userRepository.findById(request.ownerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Owner (User) not found with id: " + request.ownerId()));
            account.setOwner(owner);
        }

        if (request.createdBy() != null) {
            User createdBy = userRepository.findById(request.createdBy())
                    .orElseThrow(() -> new ResourceNotFoundException("CreatedBy (User) not found with id: " + request.createdBy()));
            account.setCreatedByUser(createdBy);
        }

        if (request.updatedBy() != null) {
            User updatedBy = userRepository.findById(request.updatedBy())
                    .orElseThrow(() -> new ResourceNotFoundException("UpdatedBy (User) not found with id: " + request.updatedBy()));
            account.setUpdatedByUser(updatedBy);
        }

        Account saved = accountRepository.save(account);
        return toAccountResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AccountResponse> getAllAccounts(Pageable pageable) {
        return accountRepository.findAll(pageable).map(this::toAccountResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccountResponse> getAccountsByOwner(UUID ownerId) {
        return accountRepository.findByOwnerId(ownerId).stream().map(this::toAccountResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AccountResponse getAccountById(UUID id) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + id));
        return toAccountResponse(account);
    }

    @Override
    @Transactional
    public AccountResponse updateAccount(UUID id, UpdateAccountRequest request) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + id));

        account.setName(request.name().trim());
        account.setBusinessLine(request.businessLine());
        account.setCountry(request.country());
        account.setWebsiteUrl(request.websiteUrl());
        account.setTier(request.tier());
        if (request.status() != null) {
            account.setStatus(request.status());
        }
        account.setDealSide(request.dealSide());
        account.setSourceRef(request.sourceRef());
        account.setContactMapping(request.contactMapping());
        account.setFundInfo(request.fundInfo());
        account.setNote(request.note());
        account.setUpdatedDate(request.updatedDate() != null ? request.updatedDate() : LocalDate.now());

        if (request.categoryId() != null) {
            Category category = categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + request.categoryId()));
            account.setCategory(category);
        } else {
            account.setCategory(null);
        }

        if (request.subCategoryId() != null) {
            SubCategory subCategory = subCategoryRepository.findById(request.subCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("SubCategory not found with id: " + request.subCategoryId()));
            account.setSubCategory(subCategory);
        } else {
            account.setSubCategory(null);
        }

        if (request.serviceId() != null) {
            com.rin.sagasia.entity.Service service = serviceRepository.findById(request.serviceId())
                    .orElseThrow(() -> new ResourceNotFoundException("Service not found with id: " + request.serviceId()));
            account.setService(service);
        } else {
            account.setService(null);
        }

        if (request.ownerId() != null) {
            User owner = userRepository.findById(request.ownerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Owner (User) not found with id: " + request.ownerId()));
            account.setOwner(owner);
        } else {
            account.setOwner(null);
        }

        if (request.updatedBy() != null) {
            User updatedBy = userRepository.findById(request.updatedBy())
                    .orElseThrow(() -> new ResourceNotFoundException("UpdatedBy (User) not found with id: " + request.updatedBy()));
            account.setUpdatedByUser(updatedBy);
        }

        Account updated = accountRepository.save(account);
        return toAccountResponse(updated);
    }

    @Override
    @Transactional
    public void deleteAccount(UUID id) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + id));
        accountRepository.delete(account);
    }

    private AccountResponse toAccountResponse(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getName(),
                account.getBusinessLine(),
                account.getCountry(),
                account.getWebsiteUrl(),
                account.getCategory() != null ? account.getCategory().getId() : null,
                account.getCategory() != null ? account.getCategory().getName() : null,
                account.getSubCategory() != null ? account.getSubCategory().getId() : null,
                account.getSubCategory() != null ? account.getSubCategory().getName() : null,
                account.getTier(),
                account.getOwner() != null ? account.getOwner().getId() : null,
                account.getOwner() != null ? account.getOwner().getName() : null,
                account.getStatus(),
                account.getDealSide(),
                account.getService() != null ? account.getService().getId() : null,
                account.getService() != null ? account.getService().getName() : null,
                account.getSourceRef(),
                account.getContactMapping(),
                account.getFundInfo(),
                account.getNote(),
                account.getCreatedByUser() != null ? account.getCreatedByUser().getId() : null,
                account.getCreatedByUser() != null ? account.getCreatedByUser().getName() : null,
                account.getCreatedDate(),
                account.getUpdatedByUser() != null ? account.getUpdatedByUser().getId() : null,
                account.getUpdatedByUser() != null ? account.getUpdatedByUser().getName() : null,
                account.getUpdatedDate(),
                account.getCreatedAt(),
                account.getUpdatedAt()
        );
    }
}

