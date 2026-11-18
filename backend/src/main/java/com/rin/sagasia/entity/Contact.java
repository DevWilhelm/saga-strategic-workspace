package com.rin.sagasia.entity;

import com.rin.sagasia.enums.ContactStatus;
import com.rin.sagasia.enums.RelationshipStatus;
import com.rin.sagasia.enums.Tier;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Entity
// Indexes for the list filters and per-page lookups; PostgreSQL does not index foreign keys itself.
@Table(name = "contacts", indexes = {
        @Index(name = "idx_contacts_company", columnList = "company_id"),
        @Index(name = "idx_contacts_owner", columnList = "owner_id"),
        @Index(name = "idx_contacts_updated_date", columnList = "updated_date")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Contact extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    private Account company;

    @Column(name = "target_role")
    private String targetRole;

    @Column(name = "persona_category")
    private String personaCategory;

    @Column(name = "role_keyword")
    private String roleKeyword;

    @Enumerated(EnumType.STRING)
    @Column(name = "tier")
    @Builder.Default
    private Tier tier = Tier.TIER_2;

    @Column(name = "linkedin_search_name")
    private String linkedinSearchName;

    @Column(name = "linkedin_profile_url")
    private String linkedinProfileUrl;

    @Column(name = "email")
    private String email;

    @Column(name = "phone")
    private String phone;

    @Column(name = "phone_no")
    private String phoneNo;

    @Column(name = "target_angle")
    private String targetAngle;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    @Builder.Default
    private ContactStatus status = ContactStatus.ACTIVE;

    @Column(name = "next_step")
    private String nextStep;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private User owner;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(name = "relationship_status")
    @Builder.Default
    private RelationshipStatus relationshipStatus = RelationshipStatus.WARM;

    @Column(name = "is_closed", nullable = false)
    @Builder.Default
    private Boolean isClosed = false;

    @Column(name = "remark", columnDefinition = "TEXT")
    private String remark;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdByUser;

    @Column(name = "created_date")
    private LocalDate createdDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    private User updatedByUser;

    @Column(name = "updated_date")
    private LocalDate updatedDate;

    @Column(name = "stage", length = 20)
    @Builder.Default
    private String stage = "INTERVIEWED";

    // Where the contact is based; may differ from the company's country, so it is stored per contact.
    @Column(name = "country", length = 100)
    private String country;

    @Column(name = "department", length = 150)
    private String department;

    @Column(name = "interview_date")
    private LocalDate interviewDate;

    public String getEffectivePhone() {
        return phone != null && !phone.isBlank() ? phone : (phoneNo != null ? phoneNo : "");
    }
}

