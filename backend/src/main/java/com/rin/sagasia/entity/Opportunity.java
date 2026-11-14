package com.rin.sagasia.entity;

import com.rin.sagasia.enums.LostReason;
import com.rin.sagasia.enums.OpportunityStage;
import com.rin.sagasia.enums.PipelineKind;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
// Indexes for the list filters and per-page lookups; PostgreSQL does not index foreign keys itself.
@Table(name = "opportunities", indexes = {
        @Index(name = "idx_opportunities_account", columnList = "account_id"),
        @Index(name = "idx_opportunities_contact", columnList = "contact_id"),
        @Index(name = "idx_opportunities_owner", columnList = "owner_id"),
        @Index(name = "idx_opportunities_pipeline_stage", columnList = "pipeline, stage")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Opportunity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "pipeline", nullable = false, length = 20, columnDefinition = "varchar(20) default 'GENERAL'")
    @Builder.Default
    private PipelineKind pipeline = PipelineKind.GENERAL;

    @Column(nullable = false, length = 200)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contact_id", nullable = false)
    private Contact contact;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_line_id")
    private BusinessLine businessLine;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    private Service service;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private OpportunityStage stage = OpportunityStage.QUALIFIED;

    @Column(name = "probability")
    private Integer probability;

    @Column(name = "estimated_value", nullable = false, precision = 18, scale = 2)
    private BigDecimal estimatedValue;

    @Column(name = "final_value", precision = 18, scale = 2)
    private BigDecimal finalValue;

    @Column(name = "project_value", precision = 18, scale = 2)
    private BigDecimal projectValue;

    @Column(name = "project_fee", precision = 18, scale = 2)
    private BigDecimal projectFee;

    @Column(name = "commission_percent", precision = 5, scale = 2)
    private BigDecimal commissionPercent;

    @Column(name = "expected_close_date")
    private LocalDate expectedCloseDate;

    @Column(name = "proposal_date")
    private LocalDate proposalDate;

    @Column(name = "closed_date")
    private LocalDate closedDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "lost_reason", length = 20)
    private LostReason lostReason;

    @Column(name = "stage_changed_date", nullable = false)
    private LocalDate stageChangedDate;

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
}
