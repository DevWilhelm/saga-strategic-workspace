package com.rin.sagasia.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Entity
// Indexes for the list filters and per-page lookups; PostgreSQL does not index foreign keys itself.
@Table(name = "account_notes", indexes = {
        @Index(name = "idx_account_notes_account", columnList = "account_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountNote extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Column(name = "author_name", nullable = false)
    private String authorName;

    @Column(name = "created_date", nullable = false)
    private LocalDate createdDate;

    @Column(name = "text", nullable = false, columnDefinition = "TEXT")
    private String text;
}

