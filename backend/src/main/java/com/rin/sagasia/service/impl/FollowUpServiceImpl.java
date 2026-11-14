package com.rin.sagasia.service.impl;

import org.springframework.data.domain.PageRequest;
import com.rin.sagasia.repository.spec.FollowUpSpecifications;
import com.rin.sagasia.dto.CreateFollowUpRequest;
import com.rin.sagasia.dto.FollowUpCountsResponse;
import com.rin.sagasia.dto.FollowUpResponse;
import com.rin.sagasia.dto.LogContactRequest;
import com.rin.sagasia.dto.MarkFollowUpDoneRequest;
import com.rin.sagasia.dto.UpdateFollowUpRequest;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.FollowUp;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.Role;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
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
        if (request.contactId() == null) {
            throw new IllegalArgumentException("Contact ID is mandatory");
        }
        Contact contact = contactRepository.findById(request.contactId())
                .orElseThrow(() -> new ResourceNotFoundException("Contact not found with id: " + request.contactId()));

        FollowUp followUp = FollowUp.builder()
                .contact(contact)
                .lastContactedDate(request.lastContactedDate())
                .period(request.period())
                .dueDate(request.dueDate())
                .descriptionRemark(request.descriptionRemark() != null ? request.descriptionRemark().trim() : null)
                .action(request.action() != null ? request.action().trim() : null)
                .isDone(false)
                .doneDate(null)
                .resultNote(null)
                .build();

        if (request.ownerId() != null) {
            User owner = userRepository.findById(request.ownerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Owner (User) not found with id: " + request.ownerId()));
            followUp.setOwner(owner);
        } else if (contact.getOwner() != null) {
            followUp.setOwner(contact.getOwner());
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
        return getAllFollowUps(q, state, ownerId, null, pageable, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FollowUpResponse> getAllFollowUps(String q, String state, String ownerId, UUID contactId, Pageable pageable, UserPrincipal principal) {
        UUID targetOwnerId = null;
        if ("me".equalsIgnoreCase(ownerId) && principal != null) {
            targetOwnerId = principal.getId();
        } else if (ownerId != null && !ownerId.isBlank() && !"all".equalsIgnoreCase(ownerId)) {
            try {
                targetOwnerId = UUID.fromString(ownerId.trim());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid owner UUID format: " + ownerId);
            }
        }

        Page<FollowUp> page = followUpRepository.findAll(
                FollowUpSpecifications.matching(q, state, targetOwnerId, contactId, pageable.getSort(), LocalDate.now()),
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
        return new PageImpl<>(page.getContent().stream().map(this::toFollowUpResponse).toList(),
                pageable, page.getTotalElements());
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
        UUID targetOwnerId = null;
        if ("me".equalsIgnoreCase(ownerId) && principal != null) {
            targetOwnerId = principal.getId();
        } else if (ownerId != null && !ownerId.isBlank() && !"all".equalsIgnoreCase(ownerId)) {
            try {
                targetOwnerId = UUID.fromString(ownerId.trim());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid owner UUID format: " + ownerId);
            }
        }

        LocalDate today = LocalDate.now();
        LocalDate weekEnd = today.plusDays(7);
        List<Object[]> rows = targetOwnerId != null
                ? followUpRepository.countByStateForOwner(today, weekEnd, targetOwnerId)
                : followUpRepository.countByState(today, weekEnd);
        Object[] c = rows.isEmpty() ? new Object[6] : rows.get(0);
        long done = asLong(c[0]);
        long overdue = asLong(c[1]);
        long todayCount = asLong(c[2]);
        long weekCount = asLong(c[3]);
        long upcoming = asLong(c[4]); // dated beyond this week; undated ones count only in `all`, as before
        long all = asLong(c[5]);
        return new FollowUpCountsResponse(overdue, todayCount, weekCount, upcoming, done, all);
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
        return updateFollowUp(id, request, null);
    }

    @Override
    @Transactional
    public FollowUpResponse updateFollowUp(UUID id, UpdateFollowUpRequest request, UserPrincipal principal) {
        FollowUp followUp = followUpRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FollowUp not found with id: " + id));

        // Members can only update their own follow-ups; Admins can update any
        if (principal != null) {
            boolean isAdmin = principal.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SUPER_ADMIN"));
            boolean isOwner = followUp.getOwner() != null && followUp.getOwner().getId().equals(principal.getId());
            if (!isAdmin && !isOwner) {
                throw new org.springframework.security.access.AccessDeniedException("You can only edit follow-ups you own.");
            }
        }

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
            followUp.setDescriptionRemark(request.descriptionRemark().trim().isEmpty() ? null : request.descriptionRemark().trim());
        }
        if (request.action() != null && !request.action().isBlank()) {
            followUp.setAction(request.action().trim());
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
    public FollowUpResponse markFollowUpDone(UUID id, MarkFollowUpDoneRequest request, UserPrincipal principal) {
        FollowUp followUp = followUpRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FollowUp not found with id: " + id));

        followUp.setIsDone(true);
        followUp.setDoneDate(LocalDate.now());
        followUp.setResultNote(request.resultNote().trim());

        FollowUp saved = followUpRepository.save(followUp);

        if (request.scheduleNext() != null && request.scheduleNext().dueDate() != null
                && request.scheduleNext().action() != null && !request.scheduleNext().action().isBlank()) {
            MarkFollowUpDoneRequest.ScheduleNextRequest next = request.scheduleNext();
            User nextOwner = null;
            if (next.ownerId() != null) {
                nextOwner = userRepository.findById(next.ownerId()).orElse(null);
            }
            if (nextOwner == null) {
                nextOwner = followUp.getOwner();
            }
            if (nextOwner == null && principal != null) {
                nextOwner = userRepository.findById(principal.getId()).orElse(null);
            }

            FollowUp nextFollowUp = FollowUp.builder()
                    .contact(followUp.getContact())
                    .lastContactedDate(LocalDate.now())
                    .dueDate(next.dueDate())
                    .period(next.period())
                    .descriptionRemark(next.descriptionRemark() != null ? next.descriptionRemark().trim() : null)
                    .owner(nextOwner)
                    .action(next.action().trim())
                    .isDone(false)
                    .doneDate(null)
                    .resultNote(null)
                    .build();

            followUpRepository.save(nextFollowUp);
        }

        return toFollowUpResponse(saved);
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
    public void deleteFollowUp(UUID id, UserPrincipal principal) {
        FollowUp followUp = followUpRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FollowUp not found with id: " + id));
        // Permission check: matches frontend permissions.ts
        if (principal != null) {
            UUID ownerId = followUp.getOwner() != null ? followUp.getOwner().getId() : null;
            if (ownerId != null) {
                switch (principal.getRole()) {
                    case MEMBER -> {
                        if (!principal.getId().equals(ownerId)) {
                            throw new AccessDeniedException("You can only delete your own follow-ups.");
                        }
                    }
                    case ADMIN -> {
                        UUID ownerManagerId = (followUp.getOwner() != null && followUp.getOwner().getManagerId() != null)
                                ? followUp.getOwner().getManagerId() : null;
                        boolean isSelf = principal.getId().equals(ownerId);
                        boolean isManager = principal.getId().equals(ownerManagerId);
                        if (!isSelf && !isManager) {
                            throw new AccessDeniedException("You can only delete follow-ups for yourself or your direct reports.");
                        }
                    }
                    default -> { /* SUPER_ADMIN: unrestricted */ }
                }
            } else if (principal.getRole() == Role.MEMBER) {
                UUID contactOwnerId = (followUp.getContact() != null && followUp.getContact().getOwner() != null)
                        ? followUp.getContact().getOwner().getId() : null;
                if (!principal.getId().equals(contactOwnerId)) {
                    throw new AccessDeniedException("You can only delete your own follow-ups.");
                }
            }
        }
        followUpRepository.delete(followUp);
    }

    /** SUM() over no rows is NULL. */
    private static long asLong(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }

    private String calculateState(FollowUp followUp) {
        if (Boolean.TRUE.equals(followUp.getIsDone())) {
            return "done";
        }
        LocalDate dueDate = followUp.getDueDate();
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
        UUID contactOwnerId = (followUp.getContact() != null && followUp.getContact().getOwner() != null)
                ? followUp.getContact().getOwner().getId()
                : (followUp.getOwner() != null ? followUp.getOwner().getId() : null);
        UUID contactOwnerManagerId = (followUp.getContact() != null && followUp.getContact().getOwner() != null)
                ? followUp.getContact().getOwner().getManagerId()
                : null;
        String state = calculateState(followUp);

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
                Boolean.TRUE.equals(followUp.getIsDone()),
                followUp.getDoneDate(),
                followUp.getResultNote(),
                contactOwnerId,
                contactOwnerManagerId,
                followUp.getCreatedAt(),
                followUp.getUpdatedAt()
        );
    }
}
