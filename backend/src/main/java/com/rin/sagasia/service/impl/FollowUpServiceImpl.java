package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.CreateFollowUpRequest;
import com.rin.sagasia.dto.FollowUpResponse;
import com.rin.sagasia.dto.UpdateFollowUpRequest;
import com.rin.sagasia.entity.Contact;
import com.rin.sagasia.entity.FollowUp;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.FollowUpRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.service.FollowUpService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    public void deleteFollowUp(UUID id) {
        FollowUp followUp = followUpRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FollowUp not found with id: " + id));
        followUpRepository.delete(followUp);
    }

    private FollowUpResponse toFollowUpResponse(FollowUp followUp) {
        return new FollowUpResponse(
                followUp.getId(),
                followUp.getContact() != null ? followUp.getContact().getId() : null,
                followUp.getContact() != null ? followUp.getContact().getName() : null,
                followUp.getLastContactedDate(),
                followUp.getPeriod(),
                followUp.getDueDate(),
                followUp.getDescriptionRemark(),
                followUp.getOwner() != null ? followUp.getOwner().getId() : null,
                followUp.getOwner() != null ? followUp.getOwner().getName() : null,
                followUp.getAction(),
                followUp.getCreatedAt(),
                followUp.getUpdatedAt()
        );
    }
}

