package com.rin.sagasia.entity;

import com.rin.sagasia.enums.UpdateItemKind;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** One line of a daily update, optionally tied to a project and a task (W4, W6). */
@Entity
@Table(name = "daily_update_items", indexes = {
        @Index(name = "idx_daily_update_items_update", columnList = "update_id"),
        @Index(name = "idx_daily_update_items_project", columnList = "project_id"),
        @Index(name = "idx_daily_update_items_task", columnList = "task_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DailyUpdateItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "update_id", nullable = false)
    private DailyUpdate update;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 4)
    private UpdateItemKind kind;

    @Column(nullable = false, length = 1000)
    private String text;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id")
    private WorkProject project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "task_id")
    private WorkTask task;

    @Column(nullable = false)
    private int position;
}
