package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.work.WorkProjectRequest;
import com.rin.sagasia.dto.work.WorkProjectResponse;
import com.rin.sagasia.entity.Account;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.entity.WorkProject;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.enums.WorkProjectStatus;
import com.rin.sagasia.enums.WorkTaskStatus;
import com.rin.sagasia.exception.FieldValidationException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.*;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.WorkProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class WorkProjectServiceImpl implements WorkProjectService {

    private static final Pattern CODE = Pattern.compile("[A-Z0-9&_\\-]{1,10}");
    private static final ZoneId BANGKOK = ZoneId.of("Asia/Bangkok");

    private final WorkProjectRepository projectRepository;
    private final WorkTaskRepository taskRepository;
    private final DailyUpdateItemRepository itemRepository;
    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final WorkPlanSupport support;

    @Override
    @Transactional(readOnly = true)
    public List<WorkProjectResponse> list(UserPrincipal actor) {
        LocalDate today = support.today();
        Map<UUID, Map<WorkTaskStatus, Long>> counts = new HashMap<>();
        for (Object[] r : taskRepository.countByProjectAndStatus()) {
            counts.computeIfAbsent((UUID) r[0], k -> new EnumMap<>(WorkTaskStatus.class)).put((WorkTaskStatus) r[1], (Long) r[2]);
        }
        Map<UUID, Long> overdue = new HashMap<>();
        for (Object[] r : taskRepository.countOverdueByProject(today, WorkTaskStatus.DONE)) overdue.put((UUID) r[0], (Long) r[1]);
        Map<UUID, LocalDate> last = new HashMap<>();
        for (Object[] r : itemRepository.lastLineByProject()) last.merge((UUID) r[0], (LocalDate) r[1], WorkProjectServiceImpl::later);
        for (Object[] r : taskRepository.lastChangeByProject()) {
            if (r[1] != null) last.merge((UUID) r[0], LocalDate.ofInstant((Instant) r[1], BANGKOK), WorkProjectServiceImpl::later);
        }
        return projectRepository.findAllWithPeople().stream()
                .map(p -> toResponse(p, counts.getOrDefault(p.getId(), Map.of()), overdue.getOrDefault(p.getId(), 0L),
                        last.get(p.getId()), actor))
                .sorted(Comparator.comparing((WorkProjectResponse r) -> r.status().ordinal())
                        .thenComparing(r -> r.name().toLowerCase(Locale.ROOT)))
                .toList();
    }

    private static LocalDate later(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    @Override
    @Transactional(readOnly = true)
    public WorkProjectResponse get(UUID id, UserPrincipal actor) {
        return list(actor).stream().filter(p -> p.id().equals(id)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Project not found."));
    }

    @Override
    @Transactional
    public WorkProjectResponse create(WorkProjectRequest request, UserPrincipal actor) {
        requireAdmin(actor);
        WorkProject p = new WorkProject();
        apply(p, request, actor, true);
        WorkProject saved = projectRepository.save(p);
        return get(saved.getId(), actor);
    }

    @Override
    @Transactional
    public WorkProjectResponse update(UUID id, WorkProjectRequest request, UserPrincipal actor) {
        requireAdmin(actor);
        WorkProject p = projectRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Project not found."));
        apply(p, request, actor, false);
        projectRepository.saveAndFlush(p);
        return get(id, actor);
    }

    private static void requireAdmin(UserPrincipal actor) {
        if (!WorkPlanSupport.isAdmin(actor)) {
            throw new AccessDeniedException("Only Admins and Super Admins can create or change projects.");
        }
    }

    private void apply(WorkProject p, WorkProjectRequest r, UserPrincipal actor, boolean creating) {
        if (r == null) throw new FieldValidationException("name", "Enter a project name.");
        List<Map<String, String>> errors = new ArrayList<>();
        String name = trim(r.name());
        String code = trim(r.code()) == null ? null : trim(r.code()).toUpperCase(Locale.ROOT);
        UUID self = creating ? new UUID(0, 0) : p.getId();
        if (name == null) errors.add(error("name", "Enter a project name."));
        else if (name.length() > 120) errors.add(error("name", "Keep the name under 120 characters."));
        else if (projectRepository.existsByNameIgnoreCaseAndIdNot(name, self)) errors.add(error("name", "Another project already has this name."));
        if (code == null) errors.add(error("code", "Enter a short code, e.g. AB."));
        else if (!CODE.matcher(code).matches()) errors.add(error("code", "Use up to 10 letters or digits (& - _ allowed), e.g. AB or K&K."));
        else if (projectRepository.existsByCodeIgnoreCaseAndIdNot(code, self)) errors.add(error("code", "Another project already uses this code."));
        String client = trim(r.clientName());
        if (client != null && client.length() > 150) errors.add(error("clientName", "Keep the client name under 150 characters."));
        String description = trim(r.description());
        if (description != null && description.length() > 2000) errors.add(error("description", "Keep the description under 2000 characters."));
        User lead = null;
        if (r.leadId() != null) {
            lead = userRepository.findById(r.leadId()).filter(u -> u.getStatus() == UserStatus.ACTIVE).orElse(null);
            if (lead == null) errors.add(error("leadId", "Choose an active user as the lead."));
        }
        Account account = null;
        if (r.accountId() != null) {
            account = accountRepository.findById(r.accountId()).orElse(null);
            if (account == null) errors.add(error("accountId", "That CRM account doesn't exist."));
        }
        if (!errors.isEmpty()) throw new FieldValidationException(errors);
        p.setName(name);
        p.setCode(code);
        p.setClientName(client);
        p.setDescription(description);
        p.setLead(lead);
        if (actor.isCrmAccess()) {
            p.setAccount(account);   // leave-only users never see or change the CRM link
        }
        p.setStatus(r.status() != null ? r.status() : (creating ? WorkProjectStatus.ACTIVE : p.getStatus()));
    }

    private WorkProjectResponse toResponse(WorkProject p, Map<WorkTaskStatus, Long> counts, long overdue, LocalDate last,
                                           UserPrincipal actor) {
        Map<WorkTaskStatus, Long> all = new EnumMap<>(WorkTaskStatus.class);
        for (WorkTaskStatus s : WorkTaskStatus.values()) all.put(s, counts.getOrDefault(s, 0L));
        long open = all.entrySet().stream().filter(e -> e.getKey() != WorkTaskStatus.DONE).mapToLong(Map.Entry::getValue).sum();
        boolean crm = actor.isCrmAccess();
        Account a = p.getAccount();
        return new WorkProjectResponse(p.getId(), p.getName(), p.getCode(), p.getClientName(),
                crm && a != null ? a.getId() : null, crm && a != null ? a.getName() : null,
                p.getStatus(), WorkPlanSupport.person(p.getLead()), p.getDescription(), all, open, overdue, last,
                WorkPlanSupport.isAdmin(actor));
    }

    private static String trim(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static Map<String, String> error(String field, String message) {
        return Map.of("field", field, "message", message);
    }
}
