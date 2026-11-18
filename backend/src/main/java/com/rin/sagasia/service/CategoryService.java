package com.rin.sagasia.service;

import com.rin.sagasia.dto.CategoryResponse;
import com.rin.sagasia.dto.CreateCategoryRequest;
import com.rin.sagasia.dto.LookupOptionResponse;
import com.rin.sagasia.dto.UpdateCategoryRequest;
import com.rin.sagasia.enums.CommonStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface CategoryService {
    CategoryResponse createCategory(CreateCategoryRequest request);
    Page<CategoryResponse> getAllCategories(Pageable pageable);
    Page<CategoryResponse> getAllCategories(String q, CommonStatus status, Pageable pageable);
    List<CategoryResponse> getAllCategories();
    List<LookupOptionResponse> getCategoryOptions();
    CategoryResponse getCategoryById(UUID id);
    CategoryResponse updateCategory(UUID id, UpdateCategoryRequest request);
    CategoryResponse updateCategoryStatus(UUID id, CommonStatus status);
    void deleteCategory(UUID id);
}

