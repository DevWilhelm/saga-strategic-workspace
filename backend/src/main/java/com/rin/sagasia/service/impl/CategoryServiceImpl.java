package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.CategoryResponse;
import com.rin.sagasia.dto.CreateCategoryRequest;
import com.rin.sagasia.dto.LookupOptionResponse;
import com.rin.sagasia.dto.UpdateCategoryRequest;
import com.rin.sagasia.entity.Category;
import com.rin.sagasia.enums.CommonStatus;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.CategoryRepository;
import com.rin.sagasia.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categoryRepository;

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
        return categoryRepository.findAll(pageable).map(this::toCategoryResponse);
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

