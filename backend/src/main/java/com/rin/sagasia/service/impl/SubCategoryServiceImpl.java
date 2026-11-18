package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.CreateSubCategoryRequest;
import com.rin.sagasia.dto.LookupOptionResponse;
import com.rin.sagasia.dto.SubCategoryResponse;
import com.rin.sagasia.dto.UpdateSubCategoryRequest;
import com.rin.sagasia.entity.Category;
import com.rin.sagasia.entity.SubCategory;
import com.rin.sagasia.enums.CommonStatus;
import com.rin.sagasia.exception.BusinessConflictException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.CategoryRepository;
import com.rin.sagasia.repository.SubCategoryRepository;
import com.rin.sagasia.service.SubCategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SubCategoryServiceImpl implements SubCategoryService {

    private final SubCategoryRepository subCategoryRepository;
    private final CategoryRepository categoryRepository;
    private final AccountRepository accountRepository;

    @Override
    @Transactional
    public SubCategoryResponse createSubCategory(CreateSubCategoryRequest request) {
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + request.categoryId()));

        if (subCategoryRepository.existsByCategoryIdAndNameIgnoreCase(request.categoryId(), request.name())) {
            throw new IllegalArgumentException("SubCategory with name '" + request.name() + "' already exists under category");
        }

        SubCategory subCategory = SubCategory.builder()
                .name(request.name().trim())
                .category(category)
                .description(request.description())
                .status(request.status() != null ? request.status() : CommonStatus.ACTIVE)
                .build();

        SubCategory saved = subCategoryRepository.save(subCategory);
        return toSubCategoryResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SubCategoryResponse> getAllSubCategories(Pageable pageable) {
        return getAllSubCategories(null, null, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SubCategoryResponse> getAllSubCategories(String q, UUID categoryId, CommonStatus status, Pageable pageable) {
        List<SubCategory> all = (categoryId != null)
                ? subCategoryRepository.findByCategoryId(categoryId)
                : subCategoryRepository.findAll();

        String query = (q != null && !q.isBlank()) ? q.trim().toLowerCase() : null;

        List<SubCategory> filtered = all.stream()
                .filter(sc -> {
                    if (status != null && sc.getStatus() != status) return false;
                    if (query != null) {
                        boolean matchName = sc.getName() != null && sc.getName().toLowerCase().contains(query);
                        boolean matchDesc = sc.getDescription() != null && sc.getDescription().toLowerCase().contains(query);
                        boolean matchCat = sc.getCategory() != null && sc.getCategory().getName() != null && sc.getCategory().getName().toLowerCase().contains(query);
                        if (!matchName && !matchDesc && !matchCat) return false;
                    }
                    return true;
                })
                .toList();

        List<SubCategory> sorted = new ArrayList<>(filtered);
        if (pageable.getSort().isSorted()) {
            Sort.Order order = pageable.getSort().iterator().next();
            Comparator<SubCategory> comp = switch (order.getProperty().toLowerCase()) {
                case "createdat", "createddate" -> Comparator.comparing(SubCategory::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
                case "updatedat", "updateddate" -> Comparator.comparing(SubCategory::getUpdatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
                case "status" -> Comparator.comparing(sc -> sc.getStatus() != null ? sc.getStatus().name() : "", String.CASE_INSENSITIVE_ORDER);
                case "categoryname", "category" -> Comparator.comparing(sc -> (sc.getCategory() != null && sc.getCategory().getName() != null) ? sc.getCategory().getName() : "", String.CASE_INSENSITIVE_ORDER);
                default -> Comparator.comparing(sc -> sc.getName() != null ? sc.getName() : "", String.CASE_INSENSITIVE_ORDER);
            };
            if (order.isDescending()) {
                comp = comp.reversed();
            }
            sorted.sort(comp);
        } else {
            sorted.sort(Comparator.comparing(sc -> sc.getName() != null ? sc.getName() : "", String.CASE_INSENSITIVE_ORDER));
        }

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), sorted.size());
        List<SubCategoryResponse> pageContent = (start <= end && start < sorted.size())
                ? sorted.subList(start, end).stream().map(this::toSubCategoryResponse).toList()
                : List.of();

        return new PageImpl<>(pageContent, pageable, sorted.size());
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubCategoryResponse> getSubCategoriesByCategory(UUID categoryId) {
        return subCategoryRepository.findByCategoryId(categoryId).stream().map(this::toSubCategoryResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LookupOptionResponse> getSubCategoryOptions(UUID categoryId) {
        List<SubCategory> list = (categoryId != null)
                ? subCategoryRepository.findByCategoryIdAndStatusOrderByNameAsc(categoryId, CommonStatus.ACTIVE)
                : subCategoryRepository.findByStatusOrderByNameAsc(CommonStatus.ACTIVE);
        return list.stream()
                .map(sc -> new LookupOptionResponse(sc.getId().toString(), sc.getName()))
                .toList();
    }

    @Override
    @Transactional
    public SubCategoryResponse updateSubCategoryStatus(UUID id, CommonStatus status) {
        SubCategory subCategory = subCategoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SubCategory not found with id: " + id));
        subCategory.setStatus(status);
        return toSubCategoryResponse(subCategoryRepository.save(subCategory));
    }

    @Override
    @Transactional(readOnly = true)
    public SubCategoryResponse getSubCategoryById(UUID id) {
        SubCategory subCategory = subCategoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SubCategory not found with id: " + id));
        return toSubCategoryResponse(subCategory);
    }

    @Override
    @Transactional
    public SubCategoryResponse updateSubCategory(UUID id, UpdateSubCategoryRequest request) {
        SubCategory subCategory = subCategoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SubCategory not found with id: " + id));

        if (request.categoryId() != null && !request.categoryId().equals(subCategory.getCategory().getId())) {
            Category category = categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + request.categoryId()));
            subCategory.setCategory(category);
        }

        subCategory.setName(request.name().trim());
        subCategory.setDescription(request.description());
        if (request.status() != null) {
            subCategory.setStatus(request.status());
        }

        SubCategory updated = subCategoryRepository.save(subCategory);
        return toSubCategoryResponse(updated);
    }

    @Override
    @Transactional
    public void deleteSubCategory(UUID id) {
        SubCategory subCategory = subCategoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SubCategory not found with id: " + id));
        // Guard: must be inactive before deleting
        if (subCategory.getStatus() == CommonStatus.ACTIVE) {
            throw new BusinessConflictException("id", subCategory.getName() + " is currently active. Deactivate it before deleting.");
        }
        // Guard: cannot delete while accounts still reference this sub-category
        long accountCount = accountRepository.countBySubCategoryId(id);
        if (accountCount > 0) {
            throw new BusinessConflictException("id", subCategory.getName() + " is still used by " + accountCount + " account(s). Remove all references first.");
        }
        subCategoryRepository.delete(subCategory);
    }

    private SubCategoryResponse toSubCategoryResponse(SubCategory subCategory) {
        return new SubCategoryResponse(
                subCategory.getId(),
                subCategory.getName(),
                subCategory.getCategory() != null ? subCategory.getCategory().getId() : null,
                subCategory.getCategory() != null ? subCategory.getCategory().getName() : null,
                subCategory.getDescription(),
                subCategory.getStatus(),
                subCategory.getCreatedAt(),
                subCategory.getUpdatedAt()
        );
    }
}

