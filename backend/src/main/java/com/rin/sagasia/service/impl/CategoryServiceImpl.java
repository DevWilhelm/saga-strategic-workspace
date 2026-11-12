package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.CategoryResponse;
import com.rin.sagasia.dto.CreateCategoryRequest;
import com.rin.sagasia.dto.LookupOptionResponse;
import com.rin.sagasia.dto.UpdateCategoryRequest;
import com.rin.sagasia.entity.Category;
import com.rin.sagasia.enums.CommonStatus;
import com.rin.sagasia.exception.BusinessConflictException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.CategoryRepository;
import com.rin.sagasia.repository.SubCategoryRepository;
import com.rin.sagasia.service.CategoryService;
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
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categoryRepository;
    private final AccountRepository accountRepository;
    private final SubCategoryRepository subCategoryRepository;

    @Override
    @Transactional
    public CategoryResponse createCategory(CreateCategoryRequest request) {
        if (categoryRepository.existsByNameIgnoreCase(request.name())) {
            throw new IllegalArgumentException("Category with name '" + request.name() + "' already exists");
        }

        Category category = Category.builder()
                .name(request.name().trim())
                .description(request.description())
                .status(request.status() != null ? request.status() : CommonStatus.ACTIVE)
                .build();

        Category saved = categoryRepository.save(category);
        return toCategoryResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CategoryResponse> getAllCategories(Pageable pageable) {
        return getAllCategories(null, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CategoryResponse> getAllCategories(String q, CommonStatus status, Pageable pageable) {
        List<Category> all = categoryRepository.findAll();
        String query = (q != null && !q.isBlank()) ? q.trim().toLowerCase() : null;

        List<Category> filtered = all.stream()
                .filter(c -> {
                    if (status != null && c.getStatus() != status) return false;
                    if (query != null) {
                        boolean matchName = c.getName() != null && c.getName().toLowerCase().contains(query);
                        boolean matchDesc = c.getDescription() != null && c.getDescription().toLowerCase().contains(query);
                        if (!matchName && !matchDesc) return false;
                    }
                    return true;
                })
                .toList();

        List<Category> sorted = new ArrayList<>(filtered);
        if (pageable.getSort().isSorted()) {
            Sort.Order order = pageable.getSort().iterator().next();
            Comparator<Category> comp = switch (order.getProperty().toLowerCase()) {
                case "createdat", "createddate" -> Comparator.comparing(Category::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
                case "updatedat", "updateddate" -> Comparator.comparing(Category::getUpdatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
                case "status" -> Comparator.comparing(c -> c.getStatus() != null ? c.getStatus().name() : "", String.CASE_INSENSITIVE_ORDER);
                default -> Comparator.comparing(c -> c.getName() != null ? c.getName() : "", String.CASE_INSENSITIVE_ORDER);
            };
            if (order.isDescending()) {
                comp = comp.reversed();
            }
            sorted.sort(comp);
        } else {
            sorted.sort(Comparator.comparing(c -> c.getName() != null ? c.getName() : "", String.CASE_INSENSITIVE_ORDER));
        }

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), sorted.size());
        List<CategoryResponse> pageContent = (start <= end && start < sorted.size())
                ? sorted.subList(start, end).stream().map(this::toCategoryResponse).toList()
                : List.of();

        return new PageImpl<>(pageContent, pageable, sorted.size());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryResponse> getAllCategories() {
        return categoryRepository.findAll().stream().map(this::toCategoryResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LookupOptionResponse> getCategoryOptions() {
        return categoryRepository.findByStatusOrderByNameAsc(CommonStatus.ACTIVE)
                .stream()
                .map(c -> new LookupOptionResponse(c.getId().toString(), c.getName()))
                .toList();
    }

    @Override
    @Transactional
    public CategoryResponse updateCategoryStatus(UUID id, CommonStatus status) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id));
        category.setStatus(status);
        return toCategoryResponse(categoryRepository.save(category));
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryResponse getCategoryById(UUID id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id));
        return toCategoryResponse(category);
    }

    @Override
    @Transactional
    public CategoryResponse updateCategory(UUID id, UpdateCategoryRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id));

        category.setName(request.name().trim());
        category.setDescription(request.description());
        if (request.status() != null) {
            category.setStatus(request.status());
        }

        Category updated = categoryRepository.save(category);
        return toCategoryResponse(updated);
    }

    @Override
    @Transactional
    public void deleteCategory(UUID id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + id));
        // Guard: must be inactive before deleting
        if (category.getStatus() == CommonStatus.ACTIVE) {
            throw new BusinessConflictException("id", category.getName() + " is currently active. Deactivate it before deleting.");
        }
        // Guard: cannot delete while accounts still reference this category
        long accountCount = accountRepository.countByCategoryId(id);
        if (accountCount > 0) {
            throw new BusinessConflictException("id", category.getName() + " is still used by " + accountCount + " account(s). Remove all references first.");
        }
        // Guard: cannot delete while sub-categories reference this category
        long subCount = subCategoryRepository.countByCategoryId(id);
        if (subCount > 0) {
            throw new BusinessConflictException("id", category.getName() + " still has " + subCount + " sub-category(s). Delete them first.");
        }
        categoryRepository.delete(category);
    }

    private CategoryResponse toCategoryResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getDescription(),
                category.getStatus(),
                category.getCreatedAt(),
                category.getUpdatedAt()
        );
    }
}

