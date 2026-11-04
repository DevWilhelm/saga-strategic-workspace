package com.rin.sagasia.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "account_notes")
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

