package com.rin.sagasia.service;

import com.rin.sagasia.dto.CreateServiceRequest;
import com.rin.sagasia.dto.ServiceResponse;
import com.rin.sagasia.dto.UpdateServiceRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface ServiceEntityService {
    ServiceResponse createService(CreateServiceRequest request);
    Page<ServiceResponse> getAllServices(Pageable pageable);
    List<ServiceResponse> getAllServices();
    ServiceResponse getServiceById(UUID id);
    ServiceResponse updateService(UUID id, UpdateServiceRequest request);
    void deleteService(UUID id);
}

