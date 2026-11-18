package com.rin.sagasia.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
// Indexes for the list filters and per-page lookups; PostgreSQL does not index foreign keys itself.
@Table(name = "files", indexes = {
        @Index(name = "idx_files_account", columnList = "account_id"),
        @Index(name = "idx_files_contact", columnList = "contact_id"),
        @Index(name = "idx_files_user", columnList = "user_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FileEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "file_url", nullable = false)
    private String fileUrl;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id")
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contact_id")
    private Contact contact;

    @Column(name = "file_size")
    private Long fileSize;

    @Column(name = "content_type")
    private String contentType;

    @Column(name = "storage_path")
    private String storagePath;
}

