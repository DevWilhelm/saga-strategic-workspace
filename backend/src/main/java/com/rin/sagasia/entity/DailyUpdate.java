package com.rin.sagasia.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One person's update for one working day (SPEC.md, 12.2 W3). */
@Entity
@Table(name = "daily_updates",
        uniqueConstraints = @UniqueConstraint(name = "uk_daily_updates_user_date", columnNames = {"user_id", "work_date"}),
        indexes = @Index(name = "idx_daily_updates_work_date", columnList = "work_date"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DailyUpdate extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Column(columnDefinition = "TEXT")
    private String blockers;

    /** Changed after its day was over (W10). */
    @Column(nullable = false)
    @Builder.Default
    private boolean edited = false;

    /** Came from the Excel tracker (W17). */
    @Column(nullable = false)
    @Builder.Default
    private boolean imported = false;

    @OneToMany(mappedBy = "update", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("kind ASC, position ASC")
    @Builder.Default
    private List<DailyUpdateItem> items = new ArrayList<>();
}
