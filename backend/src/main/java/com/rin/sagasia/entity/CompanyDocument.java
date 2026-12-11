package com.rin.sagasia.entity;

import com.rin.sagasia.enums.DocumentFileType;
import com.rin.sagasia.enums.DocumentVisibility;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/** A work file in the Documents module (SPEC.md, section 11). Not linked to CRM accounts or contacts. */
@Entity
@Table(name = "documents", indexes = {
        @Index(name = "idx_documents_project", columnList = "project"),
        @Index(name = "idx_documents_uploaded_by", columnList = "uploaded_by"),
        @Index(name = "idx_documents_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyDocument extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(length = 120)
    private String project;

    /** Comma-separated, e.g. "policy,template". */
    @Column(columnDefinition = "TEXT")
    private String tags;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private DocumentVisibility visibility = DocumentVisibility.EVERYONE;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "content_type", nullable = false, length = 150)
    private String contentType;

    @Enumerated(EnumType.STRING)
    @Column(name = "file_type", nullable = false, length = 20)
    private DocumentFileType fileType;

    @Column(name = "file_size", nullable = false)
    private Long fileSize;

    @Column(name = "storage_path", nullable = false, length = 500)
    private String storagePath;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_by", nullable = false)
    private User uploadedBy;

    @Column(name = "file_updated_at", nullable = false)
    private Instant fileUpdatedAt;
}
