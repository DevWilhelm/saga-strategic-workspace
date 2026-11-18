package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.CreateServiceRequest;
import com.rin.sagasia.dto.LookupOptionResponse;
import com.rin.sagasia.dto.ServiceResponse;
import com.rin.sagasia.dto.UpdateServiceRequest;
import com.rin.sagasia.entity.Service;
import com.rin.sagasia.enums.CommonStatus;
import com.rin.sagasia.exception.BusinessConflictException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.ServiceRepository;
import com.rin.sagasia.service.ServiceEntityService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
public class ServiceEntityServiceImpl implements ServiceEntityService {

    private final ServiceRepository serviceRepository;
    private final AccountRepository accountRepository;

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
        return getAllServices(null, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ServiceResponse> getAllServices(String q, CommonStatus status, Pageable pageable) {
        List<Service> all = serviceRepository.findAll();
        String query = (q != null && !q.isBlank()) ? q.trim().toLowerCase() : null;

        List<Service> filtered = all.stream()
                .filter(s -> {
                    if (status != null && s.getStatus() != status) return false;
                    if (query != null) {
                        boolean matchName = s.getName() != null && s.getName().toLowerCase().contains(query);
                        boolean matchDesc = s.getDescription() != null && s.getDescription().toLowerCase().contains(query);
                        if (!matchName && !matchDesc) return false;
                    }
                    return true;
                })
                .toList();

        List<Service> sorted = new ArrayList<>(filtered);
        if (pageable.getSort().isSorted()) {
            Sort.Order order = pageable.getSort().iterator().next();
            Comparator<Service> comp = switch (order.getProperty().toLowerCase()) {
                case "createdat", "createddate" -> Comparator.comparing(Service::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
                case "updatedat", "updateddate" -> Comparator.comparing(Service::getUpdatedAt, Comparator.nullsLast(Comparator.naturalOrder()));
                case "status" -> Comparator.comparing(s -> s.getStatus() != null ? s.getStatus().name() : "", String.CASE_INSENSITIVE_ORDER);
                default -> Comparator.comparing(s -> s.getName() != null ? s.getName() : "", String.CASE_INSENSITIVE_ORDER);
            };
            if (order.isDescending()) {
                comp = comp.reversed();
            }
            sorted.sort(comp);
        } else {
            sorted.sort(Comparator.comparing(s -> s.getName() != null ? s.getName() : "", String.CASE_INSENSITIVE_ORDER));
        }

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), sorted.size());
        List<ServiceResponse> pageContent = (start <= end && start < sorted.size())
                ? sorted.subList(start, end).stream().map(this::toServiceResponse).toList()
                : List.of();

        return new PageImpl<>(pageContent, pageable, sorted.size());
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
        // Guard: must be inactive before deleting
        if (service.getStatus() == CommonStatus.ACTIVE) {
            throw new BusinessConflictException("id", service.getName() + " is currently active. Deactivate it before deleting.");
        }
        // Guard: cannot delete while accounts still reference this service
        long accountCount = accountRepository.countByServiceId(id);
        if (accountCount > 0) {
            throw new BusinessConflictException("id", service.getName() + " is still used by " + accountCount + " account(s). Remove all references first.");
        }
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

