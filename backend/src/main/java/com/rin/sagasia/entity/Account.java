package com.rin.sagasia.entity;

import com.rin.sagasia.enums.AccountStatus;
import com.rin.sagasia.enums.DealSide;
import com.rin.sagasia.enums.Tier;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Entity
// Indexes for the list filters and per-page lookups; PostgreSQL does not index foreign keys itself.
@Table(name = "accounts", indexes = {
        @Index(name = "idx_accounts_owner", columnList = "owner_id"),
        @Index(name = "idx_accounts_business_line", columnList = "business_line_id"),
        @Index(name = "idx_accounts_category", columnList = "category_id"),
        @Index(name = "idx_accounts_updated_date", columnList = "updated_date")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Account extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(name = "business_line")
    private String businessLine;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_line_id")
    private BusinessLine businessLineEntity;

    @Column(name = "country")
    private String country;

    @Column(name = "website_url")
    private String websiteUrl;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sub_category_id")
    private SubCategory subCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "tier")
    private Tier tier;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private User owner;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    @Builder.Default
    private AccountStatus status = AccountStatus.ACTIVE;

    @Enumerated(EnumType.STRING)
    @Column(name = "deal_side")
    private DealSide dealSide;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    private Service service;

    @Column(name = "source_ref")
    private String sourceRef;

    @Column(name = "contact_mapping")
    private Long contactMapping;

    @Column(name = "fund_info")
    private String fundInfo;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;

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
}

