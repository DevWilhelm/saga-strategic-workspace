package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.CreateServiceRequest;
import com.rin.sagasia.dto.LookupOptionResponse;
import com.rin.sagasia.dto.ServiceResponse;
import com.rin.sagasia.dto.UpdateServiceRequest;
import com.rin.sagasia.entity.Service;
import com.rin.sagasia.enums.CommonStatus;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.ServiceRepository;
import com.rin.sagasia.service.ServiceEntityService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
public class ServiceEntityServiceImpl implements ServiceEntityService {

    private final ServiceRepository serviceRepository;

    @Override
    @Transactional
    public ServiceResponse createService(CreateServiceRequest request) {
        if (serviceRepository.existsByNameIgnoreCase(request.name())) {
            throw new IllegalArgumentException("Service with name '" + request.name() + "' already exists");
        }

        Service service = Service.builder()
                .name(request.name().trim())
                .description(request.description())
                .status(request.status() != null ? request.status() : CommonStatus.ACTIVE)
                .build();

        Service saved = serviceRepository.save(service);
        return toServiceResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ServiceResponse> getAllServices(Pageable pageable) {
        return serviceRepository.findAll(pageable).map(this::toServiceResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceResponse> getAllServices() {
        return serviceRepository.findAll().stream().map(this::toServiceResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LookupOptionResponse> getServiceOptions() {
        return serviceRepository.findByStatusOrderByNameAsc(CommonStatus.ACTIVE)
                .stream()
                .map(s -> new LookupOptionResponse(s.getId().toString(), s.getName()))
                .toList();
    }

    @Override
    @Transactional
    public ServiceResponse updateServiceStatus(UUID id, CommonStatus status) {
        Service service = serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found with id: " + id));
        service.setStatus(status);
        return toServiceResponse(serviceRepository.save(service));
    }

    @Override
    @Transactional(readOnly = true)
    public ServiceResponse getServiceById(UUID id) {
        Service service = serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found with id: " + id));
        return toServiceResponse(service);
    }

    @Override
    @Transactional
    public ServiceResponse updateService(UUID id, UpdateServiceRequest request) {
        Service service = serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found with id: " + id));

        service.setName(request.name().trim());
        service.setDescription(request.description());
        if (request.status() != null) {
            service.setStatus(request.status());
        }

        Service updated = serviceRepository.save(service);
        return toServiceResponse(updated);
    }

    @Override
    @Transactional
    public void deleteService(UUID id) {
        Service service = serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found with id: " + id));
        serviceRepository.delete(service);
    }

    private ServiceResponse toServiceResponse(Service service) {
        return new ServiceResponse(
                service.getId(),
                service.getName(),
                service.getDescription(),
                service.getStatus(),
                service.getCreatedAt(),
                service.getUpdatedAt()
        );
    }
}

