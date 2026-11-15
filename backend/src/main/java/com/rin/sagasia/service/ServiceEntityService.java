package com.rin.sagasia.service;

import com.rin.sagasia.dto.CreateServiceRequest;
import com.rin.sagasia.dto.LookupOptionResponse;
import com.rin.sagasia.dto.ServiceResponse;
import com.rin.sagasia.dto.UpdateServiceRequest;
import com.rin.sagasia.enums.CommonStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface ServiceEntityService {
    ServiceResponse createService(CreateServiceRequest request);
    Page<ServiceResponse> getAllServices(Pageable pageable);
    Page<ServiceResponse> getAllServices(String q, CommonStatus status, Pageable pageable);
    List<ServiceResponse> getAllServices();
    List<LookupOptionResponse> getServiceOptions();
    ServiceResponse getServiceById(UUID id);
    ServiceResponse updateService(UUID id, UpdateServiceRequest request);
    ServiceResponse updateServiceStatus(UUID id, CommonStatus status);
    void deleteService(UUID id);
}

