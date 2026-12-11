package com.rin.sagasia.service.impl;

import com.rin.sagasia.dto.CreateUserRequest;
import com.rin.sagasia.dto.UpdateUserRequest;
import com.rin.sagasia.dto.UserOptionResponse;
import com.rin.sagasia.dto.UserResponse;
import com.rin.sagasia.entity.User;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import com.rin.sagasia.exception.BusinessConflictException;
import com.rin.sagasia.exception.FieldValidationException;
import com.rin.sagasia.exception.ResourceNotFoundException;
import com.rin.sagasia.repository.AccountRepository;
import com.rin.sagasia.repository.ContactRepository;
import com.rin.sagasia.repository.FileRepository;
import com.rin.sagasia.repository.FollowUpRepository;
import com.rin.sagasia.repository.OpportunityRepository;
import com.rin.sagasia.repository.UserRepository;
import com.rin.sagasia.security.UserPrincipal;
import com.rin.sagasia.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final AccountRepository accountRepository;
    private final ContactRepository contactRepository;
    private final OpportunityRepository opportunityRepository;
    private final FollowUpRepository followUpRepository;
    private final FileRepository fileRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public UserResponse createUser(CreateUserRequest request, UserPrincipal actor) {
        // Emails are unique whatever their letter case, since sign-in ignores case.
        if (userRepository.existsByEmailIgnoreCase(request.email().trim())) {
            throw new FieldValidationException("email", "Email already in use: " + request.email().trim());
        }

        // New users are Members unless a Super Admin says otherwise.
        Role role = request.role() != null ? request.role() : Role.MEMBER;
        assertCanAssignRole(actor, role);
        UUID managerId = request.managerId();
        if (isAdmin(actor)) {
            // An Admin's new users join the Admin's own team.
            if (managerId != null && !managerId.equals(actor.getId())) {
                throw new AccessDeniedException("Admins can only add Members to their own team.");
            }
            managerId = actor.getId();
        }

        assertEmploymentDates(request.startDate(), request.probationEndDate());
        boolean crmAccess = request.crmAccess() == null || request.crmAccess();
        assertLeaveOnlyIsMember(crmAccess, role);

        User user = User.builder()
                .name(request.name().trim())
                .code(request.code())
                .displayName(request.displayName())
                .username(request.effectiveUsername())
                .email(request.email().trim())
                .phone(request.effectivePhone())
                .phoneNo(request.effectivePhone())
                .managerId(managerId)
                .password(passwordEncoder.encode(request.password()))
                .role(role)
                .status(request.status() != null ? request.status() : UserStatus.ACTIVE)
                .employmentType(request.employmentType())
                .startDate(request.startDate())
                .probationEndDate(request.probationEndDate())
                .crmAccess(crmAccess)
                .build();

        User saved = userRepository.save(user);
        return toUserResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserResponse> getAllUsers(Pageable pageable) {
        return userRepository.findAll(pageable).map(this::toUserResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserResponse> getAllUsers(String q, Role role, UserStatus status, UUID managerId, Boolean crmAccess, Pageable pageable, UserPrincipal actor) {
        List<User> all = userRepository.findAll();
        // Admins see themselves and their own team; only Super Admins see everyone.
        boolean teamOnly = actor != null && actor.getRole() == Role.ADMIN;
        List<User> filtered = all.stream()
                .filter(u -> !teamOnly || actor.getId().equals(u.getId()) || actor.getId().equals(u.getManagerId()))
                .filter(u -> {
                    if (role != null && u.getRole() != role) return false;
                    if (status != null && u.getStatus() != status) return false;
                    if (managerId != null && !managerId.equals(u.getManagerId())) return false;
                    if (crmAccess != null && u.hasCrmAccess() != crmAccess) return false;
                    if (q != null && !q.isBlank()) {
                        String query = q.toLowerCase();
                        boolean nameMatch = u.getName() != null && u.getName().toLowerCase().contains(query);
                        boolean emailMatch = u.getEmail() != null && u.getEmail().toLowerCase().contains(query);
                        boolean usernameMatch = u.getUsername() != null && u.getUsername().toLowerCase().contains(query);
                        boolean codeMatch = u.getCode() != null && u.getCode().toLowerCase().contains(query);
                        return nameMatch || emailMatch || usernameMatch || codeMatch;
                    }
                    return true;
                })
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), filtered.size());
        List<UserResponse> pageContent = (start <= end && start < filtered.size())
                ? filtered.subList(start, end).stream().map(this::toUserResponse).toList()
                : List.of();

        return new PageImpl<>(pageContent, pageable, filtered.size());
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream().map(this::toUserResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserOptionResponse> getUserOptions(boolean includeLeaveOnly) {
        return userRepository.findByStatusOrderByNameAsc(UserStatus.ACTIVE)
                .stream()
                .filter(u -> includeLeaveOnly || u.hasCrmAccess())
                .map(u -> new UserOptionResponse(
                        u.getId().toString(),
                        u.getName(),
                        u.getCode() != null ? u.getCode() : (u.getName().length() >= 2 ? u.getName().substring(0, 2).toUpperCase() : u.getName().toUpperCase()),
                        u.getPhotoUrl()
                ))
                .toList();
    }

    @Override
    @Transactional
    public UserResponse updateUserStatus(UUID id, UserStatus status, UserPrincipal actor) {
        if (actor != null && id.equals(actor.getId()) && status == UserStatus.INACTIVE) {
            throw new BusinessConflictException("You cannot deactivate your own active account.");
        }

        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        assertCanManage(actor, user);

        if (user.getRole() == Role.SUPER_ADMIN && status == UserStatus.INACTIVE) {
            throw new BusinessConflictException("The Super Admin account cannot be deactivated or demoted.");
        }

        user.setStatus(status);
        return toUserResponse(userRepository.save(user));
    }

    @Override
    @Transactional
    public void resetPassword(UUID id, String newPassword, UserPrincipal actor) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        // Without this, an Admin could reset the Super Admin's password and sign in as them.
        assertCanManage(actor, user);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(UUID id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        return toUserResponse(user);
    }

    @Override
    @Transactional
    public UserResponse updateUser(UUID id, UpdateUserRequest request, UserPrincipal actor) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        boolean editingSelf = actor != null && actor.getId().equals(user.getId());
        boolean roleChanges = request.role() != null && request.role() != user.getRole();
        if (isAdmin(actor) && editingSelf) {
            // Admins may update their own details, but not their own role, status or manager.
            if (roleChanges) {
                throw new AccessDeniedException("You cannot change your own role.");
            }
            if (request.status() != null && request.status() != user.getStatus()) {
                throw new AccessDeniedException("You cannot change your own status.");
            }
            if (request.managerId() != null && !request.managerId().equals(user.getManagerId())) {
                throw new AccessDeniedException("You cannot change your own manager.");
            }
        } else {
            assertCanManage(actor, user);
            if (isAdmin(actor) && request.managerId() != null && !request.managerId().equals(actor.getId())) {
                throw new AccessDeniedException("Admins can only keep Members in their own team.");
            }
        }
        if (roleChanges) {
            assertCanAssignRole(actor, request.role());
        }

        user.setName(request.name().trim());
        user.setCode(request.code());
        if (request.displayName() != null) {
            user.setDisplayName(request.displayName());
        }
        if (request.effectiveUsername() != null) {
            user.setUsername(request.effectiveUsername());
        }
        if (request.email() != null && !request.email().isBlank()) {
            String newEmail = request.email().trim();
            if (userRepository.existsByEmailIgnoreCaseAndIdNot(newEmail, user.getId())) {
                throw new FieldValidationException("email", "Email already in use: " + newEmail);
            }
            user.setEmail(newEmail);
        }
        if (request.effectivePhone() != null) {
            user.setPhone(request.effectivePhone());
            user.setPhoneNo(request.effectivePhone());
        }
        if (request.managerId() != null) {
            user.setManagerId(request.managerId());
        }
        // The three employment fields are saved together whenever the form sends an employment type,
        // so a probation date can be cleared by sending it empty.
        if (request.employmentType() != null) {
            assertEmploymentDates(request.startDate(), request.probationEndDate());
            user.setEmploymentType(request.employmentType());
            user.setStartDate(request.startDate());
            user.setProbationEndDate(request.probationEndDate());
        }

        if (user.getRole() == Role.SUPER_ADMIN) {
            if (request.role() != null && request.role() != Role.SUPER_ADMIN) {
                throw new BusinessConflictException("The Super Admin account cannot be demoted.");
            }
            if (request.status() != null && request.status() == UserStatus.INACTIVE) {
                throw new BusinessConflictException("The Super Admin account cannot be deactivated.");
            }
        }

        // Section 10: leave-only users are always Members (D3) and own no CRM records (D9).
        boolean crmAfter = request.crmAccess() != null ? request.crmAccess() : user.hasCrmAccess();
        assertLeaveOnlyIsMember(crmAfter, request.role() != null ? request.role() : user.getRole());
        if (!crmAfter && user.hasCrmAccess()) {
            assertOwnsNoCrmRecords(user);
        }
        user.setCrmAccess(crmAfter);

        if (request.role() != null) {
            user.setRole(request.role());
        }

        if (request.status() != null) {
            user.setStatus(request.status());
        }

        if (request.password() != null && !request.password().isBlank()) {
            user.setPassword(passwordEncoder.encode(request.password()));
        }

        User updated = userRepository.save(user);
        return toUserResponse(updated);
    }

    @Override
    @Transactional
    public void deleteUser(UUID id, UserPrincipal actor) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        if (user.getRole() == Role.SUPER_ADMIN) {
            throw new BusinessConflictException("The Super Admin account cannot be deleted.");
        }
        assertCanManage(actor, user);

        // Explicit checks, so the reason is shown instead of a database error.
        List<String> blockers = new ArrayList<>();
        addBlocker(blockers, accountRepository.countByOwnerId(id), "account");
        addBlocker(blockers, contactRepository.countByOwnerId(id), "contact");
        addBlocker(blockers, opportunityRepository.countByOwnerId(id), "deal");
        addBlocker(blockers, followUpRepository.countByOwnerId(id), "follow-up");
        addBlocker(blockers, fileRepository.countByUserId(id), "uploaded file");
        if (!blockers.isEmpty()) {
            throw new BusinessConflictException("id", user.getName() + " still owns " + String.join(", ", blockers)
                    + ". Reassign them first, or deactivate the user instead.");
        }
        long team = userRepository.countByManagerId(id);
        if (team > 0) {
            throw new BusinessConflictException("id", user.getName() + " manages " + team + " team member"
                    + (team == 1 ? "" : "s") + ". Move them to another Admin first, or deactivate the user instead.");
        }
        try {
            userRepository.delete(user);
            userRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            // Still referenced as the author of records (created by, updated by, stage history).
            throw new BusinessConflictException("id", user.getName()
                    + " is recorded as the author of existing records, so the account can't be deleted. Deactivate the user instead.");
        }
    }

    private static void addBlocker(List<String> blockers, long count, String noun) {
        if (count > 0) {
            blockers.add(count + " " + noun + (count == 1 ? "" : "s"));
        }
    }

    // ---- Who may manage whom (mirrors the frontend's UserTable and UserForm rules) ----
    //   Super Admin: anyone (the Super Admin account's own protections are checked above).
    //   Admin: only Members whose manager is that Admin.
    //   Nobody can hand out the Super Admin role; Admins can only hand out Member.
    // A null actor means an internal call (seeding, tests), which is not restricted.

    private static boolean isAdmin(UserPrincipal actor) {
        return actor != null && actor.getRole() == Role.ADMIN;
    }

    private void assertCanManage(UserPrincipal actor, User target) {
        if (actor == null || actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        boolean ownMember = actor.getRole() == Role.ADMIN
                && target.getRole() == Role.MEMBER
                && Objects.equals(actor.getId(), target.getManagerId());
        if (!ownMember) {
            throw new AccessDeniedException("Admins can only manage Members in their own team.");
        }
    }

    private void assertCanAssignRole(UserPrincipal actor, Role role) {
        if (role == Role.SUPER_ADMIN) {
            throw new AccessDeniedException("The Super Admin role cannot be assigned.");
        }
        if (actor != null && actor.getRole() != Role.SUPER_ADMIN && role != Role.MEMBER) {
            throw new AccessDeniedException("Admins can only create or assign the Member role.");
        }
    }

    private UserResponse toUserResponse(User user) {
        String username = user.getUsername() != null && !user.getUsername().isBlank()
                ? user.getUsername()
                : (user.getDisplayName() != null && !user.getDisplayName().isBlank()
                ? user.getDisplayName()
                : (user.getEmail() != null && user.getEmail().contains("@")
                ? user.getEmail().substring(0, user.getEmail().indexOf('@'))
                : user.getName().toLowerCase().replace(" ", ".")));

        String managerName = null;
        if (user.getManagerId() != null) {
            managerName = userRepository.findById(user.getManagerId())
                    .map(User::getName)
                    .orElse(null);
        }

        List<String> permissions = (user.getRole() == Role.MEMBER)
                ? List.of(
                "dashboard.view", "accounts.view", "account.create", "account.edit",
                "account.import", "account.template", "account.export", "contacts.view"
        )
                : List.of(
                "dashboard.view", "accounts.view", "account.create", "account.edit",
                "account.reassignOwner", "account.import", "account.template",
                "account.export", "contacts.view", "lookup.manage", "user.manage"
        );

        int accountCount = (int) accountRepository.countByOwnerId(user.getId());
        int contactCount = (int) contactRepository.countByOwnerId(user.getId());

        String createdDate = user.getCreatedAt() != null ? user.getCreatedAt().toString().substring(0, 10) : null;
        String updatedDate = user.getUpdatedAt() != null ? user.getUpdatedAt().toString().substring(0, 10) : null;

        String phone = user.getPhone() != null && !user.getPhone().isBlank() ? user.getPhone() : user.getPhoneNo();

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getCode(),
                user.getDisplayName(),
                username,
                user.getEmail(),
                phone,
                phone,
                user.getPhotoUrl(),
                user.getRole(),
                user.getStatus(),
                user.getManagerId(),
                managerName,
                permissions,
                List.of("ROLE_" + user.getRole().name()),
                accountCount,
                contactCount,
                createdDate,
                updatedDate,
                user.getEmploymentType(),
                user.getStartDate(),
                user.getProbationEndDate(),
                user.hasCrmAccess()
        );
    }

    /** D3: Admin and Super Admin powers are CRM administration, so leave-only users are always Members. */
    private static void assertLeaveOnlyIsMember(boolean crmAccess, Role role) {
        if (!crmAccess && role != Role.MEMBER) {
            throw new FieldValidationException("crmAccess", "Leave-only users are always Members. Choose CRM and Leave for an Admin.");
        }
    }

    /** D9: someone who still owns accounts, contacts or deals can't become leave-only. */
    private void assertOwnsNoCrmRecords(User user) {
        long accounts = accountRepository.countByOwnerId(user.getId());
        long contacts = contactRepository.countByOwnerId(user.getId());
        long deals = opportunityRepository.countByOwnerId(user.getId());
        if (accounts + contacts + deals > 0) {
            throw new BusinessConflictException("crmAccess", user.getName() + " still owns " + accounts + " accounts, "
                    + contacts + " contacts and " + deals + " deals. Reassign them first.");
        }
    }

    private static void assertEmploymentDates(java.time.LocalDate startDate, java.time.LocalDate probationEndDate) {
        if (probationEndDate != null && startDate == null) {
            throw new FieldValidationException("startDate", "Enter the start date as well as the probation end date.");
        }
        if (probationEndDate != null && probationEndDate.isBefore(startDate)) {
            throw new FieldValidationException("probationEndDate", "Probation can't end before the start date.");
        }
    }
}
