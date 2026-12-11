package com.rin.sagasia.entity;

import com.rin.sagasia.enums.EmploymentType;
import com.rin.sagasia.enums.Role;
import com.rin.sagasia.enums.UserStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(name = "code")
    private String code;

    @Column(name = "username")
    private String username;

    @Column(name = "display_name")
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private Role role = Role.ADMIN;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private UserStatus status = UserStatus.ACTIVE;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "phone")
    private String phone;

    @Column(name = "phone_no")
    private String phoneNo;

    @Column(name = "photo_url")
    private String photoUrl;

    @Column(name = "manager_id")
    private UUID managerId;

    @Column(nullable = false)
    private String password;

    // Employment details for leave (SPEC.md, Leave Requests). Empty until an admin fills them in;
    // a person can't apply for leave before that.
    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", length = 20)
    private EmploymentType employmentType;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "probation_end_date")
    private LocalDate probationEndDate;

    /** false = leave-only user: Leave and their own profile only, no CRM (SPEC.md, section 10). */
    @Column(name = "crm_access", nullable = false)
    @Builder.Default
    private Boolean crmAccess = true;

    public boolean hasCrmAccess() {
        return crmAccess == null || crmAccess;
    }

    /** A user made with `new User()` rather than the builder gets CRM access, like every existing user. */
    @PrePersist
    @PreUpdate
    void defaultCrmAccess() {
        if (crmAccess == null) {
            crmAccess = true;
        }
    }
}
