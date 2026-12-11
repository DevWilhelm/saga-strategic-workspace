package com.rin.sagasia.entity;

import com.rin.sagasia.enums.WorkProjectStatus;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** A Work Plan project (SPEC.md, section 12). */
@Entity
@Table(name = "work_projects")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkProject extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 120, unique = true)
    private String name;

    /** Short code people type at the start of a line, e.g. "AB". Stored upper case. */
    @Column(nullable = false, length = 10, unique = true)
    private String code;

    @Column(name = "client_name", length = 150)
    private String clientName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id")
    private Account account;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private WorkProjectStatus status = WorkProjectStatus.ACTIVE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lead_id")
    private User lead;

    @Column(columnDefinition = "TEXT")
    private String description;
}
