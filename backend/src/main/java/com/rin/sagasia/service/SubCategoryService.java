package com.rin.sagasia.service;

import com.rin.sagasia.dto.CreateSubCategoryRequest;
import com.rin.sagasia.dto.LookupOptionResponse;
import com.rin.sagasia.dto.SubCategoryResponse;
import com.rin.sagasia.dto.UpdateSubCategoryRequest;
import com.rin.sagasia.enums.CommonStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface SubCategoryService {
    SubCategoryResponse createSubCategory(CreateSubCategoryRequest request);
    Page<SubCategoryResponse> getAllSubCategories(Pageable pageable);
    Page<SubCategoryResponse> getAllSubCategories(String q, UUID categoryId, CommonStatus status, Pageable pageable);
    List<SubCategoryResponse> getSubCategoriesByCategory(UUID categoryId);
    List<LookupOptionResponse> getSubCategoryOptions(UUID categoryId);
    SubCategoryResponse getSubCategoryById(UUID id);
    SubCategoryResponse updateSubCategory(UUID id, UpdateSubCategoryRequest request);
    SubCategoryResponse updateSubCategoryStatus(UUID id, CommonStatus status);
    void deleteSubCategory(UUID id);
}

