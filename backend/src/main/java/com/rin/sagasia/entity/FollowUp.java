package com.rin.sagasia.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "follow_ups")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FollowUp extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contact_id", nullable = false)
    private Contact contact;

    @Column(name = "last_contacted_date")
    private LocalDate lastContactedDate;

    @Column(name = "period")
    private Integer period;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "description_remark", columnDefinition = "TEXT")
    private String descriptionRemark;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private User owner;

    @Column(name = "action")
    private String action;

    @Column(name = "is_done", nullable = false)
    @Builder.Default
    private Boolean isDone = false;

    @Column(name = "done_date")
    private LocalDate doneDate;

    @Column(name = "result_note", columnDefinition = "TEXT")
    private String resultNote;
}

