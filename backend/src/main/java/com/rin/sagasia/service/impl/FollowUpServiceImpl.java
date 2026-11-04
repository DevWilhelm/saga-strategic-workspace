package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.CreateFollowUpRequest;
import com.rin.sagasia.dto.FollowUpCountsResponse;
import com.rin.sagasia.dto.FollowUpResponse;
import com.rin.sagasia.dto.LogContactRequest;
import com.rin.sagasia.dto.UpdateFollowUpRequest;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.FollowUp;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.FollowUpRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.FollowUpService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FollowUpServiceImpl implements FollowUpService {

    private final FollowUpRepository followUpRepository;
    private final ContactRepository contactRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public FollowUpResponse createFollowUp(CreateFollowUpRequest request) {
        Contact contact = contactRepository.findById(request.contactId())
                .orElseThrow(() -> new ResourceNotFoundException("Contact not found with id: " + request.contactId()));

        FollowUp followUp = FollowUp.builder()
                .contact(contact)
                .lastContactedDate(request.lastContactedDate())
                .period(request.period())
                .dueDate(request.dueDate())
                .descriptionRemark(request.descriptionRemark())
                .action(request.action())
                .build();

        if (request.ownerId() != null) {
            User owner = userRepository.findById(request.ownerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Owner (User) not found with id: " + request.ownerId()));
            followUp.setOwner(owner);
        }

        FollowUp saved = followUpRepository.save(followUp);
        return toFollowUpResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FollowUpResponse> getAllFollowUps(Pageable pageable) {
        return followUpRepository.findAll(pageable).map(this::toFollowUpResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FollowUpResponse> getAllFollowUps(String q, String state, String ownerId, Pageable pageable, UserPrincipal principal) {
        UUID targetOwnerId = null;
        if ("me".equalsIgnoreCase(ownerId) && principal != null) {
            targetOwnerId = principal.getId();
        } else if (ownerId != null && !ownerId.isBlank() && !"all".equalsIgnoreCase(ownerId)) {
            try {
                targetOwnerId = UUID.fromString(ownerId);
            } catch (Exception ignored) {}
        }

        List<FollowUp> all = (targetOwnerId != null)
                ? followUpRepository.findByOwnerId(targetOwnerId)
                : followUpRepository.findAll();

        final UUID finalOwnerId = targetOwnerId;
        List<FollowUp> filtered = all.stream()
                .filter(f -> {
                    if (finalOwnerId != null && (f.getOwner() == null || !finalOwnerId.equals(f.getOwner().getId()))) {
                        return false;
                    }
                    if (state != null && !state.isBlank() && !"all".equalsIgnoreCase(state)) {
                        String itemState = calculateState(f.getDueDate());
                        if (!state.equalsIgnoreCase(itemState)) {
                            return false;
                        }
                    }
                    if (q != null && !q.isBlank()) {
                        String query = q.toLowerCase();
                        boolean actionMatch = f.getAction() != null && f.getAction().toLowerCase().contains(query);
                        boolean contactMatch = f.getContact() != null && f.getContact().getName() != null && f.getContact().getName().toLowerCase().contains(query);
                        boolean companyMatch = f.getContact() != null && f.getContact().getCompany() != null && f.getContact().getCompany().getName() != null && f.getContact().getCompany().getName().toLowerCase().contains(query);
                        return actionMatch || contactMatch || companyMatch;
                    }
                    return true;
                })
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), filtered.size());
        List<FollowUpResponse> pageContent = (start <= end && start < filtered.size())
                ? filtered.subList(start, end).stream().map(this::toFollowUpResponse).toList()
                : List.of();

        return new PageImpl<>(pageContent, pageable, filtered.size());
    }

    @Override
    @Transactional(readOnly = true)
    public List<FollowUpResponse> getFollowUpsByContact(UUID contactId) {
        return followUpRepository.findByContactId(contactId).stream().map(this::toFollowUpResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FollowUpResponse> getFollowUpsByOwner(UUID ownerId) {
        return followUpRepository.findByOwnerId(ownerId).stream().map(this::toFollowUpResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public FollowUpCountsResponse getFollowUpCounts(String ownerId, UserPrincipal principal) {
        List<FollowUp> list;
        UUID targetOwnerId = null;
        if ("me".equalsIgnoreCase(ownerId) && principal != null) {
            targetOwnerId = principal.getId();
        } else if (ownerId != null && !ownerId.isBlank() && !"all".equalsIgnoreCase(ownerId)) {
            try {
                targetOwnerId = UUID.fromString(ownerId);
            } catch (Exception ignored) {}
        }

        if (targetOwnerId != null) {
            list = followUpRepository.findByOwnerId(targetOwnerId);
        } else {
            list = followUpRepository.findAll();
        }

        LocalDate today = LocalDate.now();
        LocalDate weekEnd = today.plusDays(7);

        long overdue = 0;
        long todayCount = 0;
        long weekCount = 0;
        long upcoming = 0;

        for (FollowUp f : list) {
            if (f.getDueDate() == null) continue;
            if (f.getDueDate().isBefore(today)) {
                overdue++;
            } else if (f.getDueDate().isEqual(today)) {
                todayCount++;
            } else if (!f.getDueDate().isAfter(weekEnd)) {
                weekCount++;
            } else {
                upcoming++;
            }
        }

        long all = list.size();
        return new FollowUpCountsResponse(overdue, todayCount, weekCount, upcoming, all);
    }

    @Override
    @Transactional(readOnly = true)
    public FollowUpResponse getFollowUpById(UUID id) {
        FollowUp followUp = followUpRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FollowUp not found with id: " + id));
        return toFollowUpResponse(followUp);
    }

    @Override
    @Transactional
    public FollowUpResponse updateFollowUp(UUID id, UpdateFollowUpRequest request) {
        FollowUp followUp = followUpRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FollowUp not found with id: " + id));

        if (request.contactId() != null && !request.contactId().equals(followUp.getContact().getId())) {
            Contact contact = contactRepository.findById(request.contactId())
                    .orElseThrow(() -> new ResourceNotFoundException("Contact not found with id: " + request.contactId()));
            followUp.setContact(contact);
        }

        if (request.lastContactedDate() != null) {
            followUp.setLastContactedDate(request.lastContactedDate());
        }
        if (request.period() != null) {
            followUp.setPeriod(request.period());
        }
        if (request.dueDate() != null) {
            followUp.setDueDate(request.dueDate());
        }
        if (request.descriptionRemark() != null) {
            followUp.setDescriptionRemark(request.descriptionRemark());
        }
        if (request.action() != null) {
            followUp.setAction(request.action());
        }

        if (request.ownerId() != null) {
            User owner = userRepository.findById(request.ownerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Owner (User) not found with id: " + request.ownerId()));
            followUp.setOwner(owner);
        }

        FollowUp updated = followUpRepository.save(followUp);
        return toFollowUpResponse(updated);
    }

    @Override
    @Transactional
    public FollowUpResponse logContact(UUID id, LogContactRequest request) {
        FollowUp followUp = followUpRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FollowUp not found with id: " + id));

        LocalDate today = LocalDate.now();
        if (request.contactedDate().isAfter(today)) {
            throw new IllegalArgumentException("Date contacted cannot be in the future");
        }
        if (!request.nextDueDate().isAfter(request.contactedDate())) {
            throw new IllegalArgumentException("The next due date must be after the date contacted.");
        }

        followUp.setLastContactedDate(request.contactedDate());
        followUp.setDueDate(request.nextDueDate());

        FollowUp saved = followUpRepository.save(followUp);
        return toFollowUpResponse(saved);
    }

    @Override
    @Transactional
    public void deleteFollowUp(UUID id) {
        FollowUp followUp = followUpRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FollowUp not found with id: " + id));
        followUpRepository.delete(followUp);
    }

    private String calculateState(LocalDate dueDate) {
        if (dueDate == null) return "upcoming";
        LocalDate today = LocalDate.now();
        if (dueDate.isBefore(today)) return "overdue";
        if (dueDate.isEqual(today)) return "today";
        if (!dueDate.isAfter(today.plusDays(7))) return "week";
        return "upcoming";
    }

    private FollowUpResponse toFollowUpResponse(FollowUp followUp) {
        UUID companyId = (followUp.getContact() != null && followUp.getContact().getCompany() != null)
                ? followUp.getContact().getCompany().getId()
                : null;
        String companyName = (followUp.getContact() != null && followUp.getContact().getCompany() != null)
                ? followUp.getContact().getCompany().getName()
                : null;
        String state = calculateState(followUp.getDueDate());

        return new FollowUpResponse(
                followUp.getId(),
                followUp.getContact() != null ? followUp.getContact().getId() : null,
                followUp.getContact() != null ? followUp.getContact().getName() : null,
                companyId,
                companyName,
                followUp.getLastContactedDate(),
                followUp.getPeriod(),
                followUp.getDueDate(),
                followUp.getDescriptionRemark(),
                followUp.getOwner() != null ? followUp.getOwner().getId() : null,
                followUp.getOwner() != null ? followUp.getOwner().getName() : null,
                followUp.getAction(),
                state,
                followUp.getCreatedAt(),
                followUp.getUpdatedAt()
        );
    }
}
