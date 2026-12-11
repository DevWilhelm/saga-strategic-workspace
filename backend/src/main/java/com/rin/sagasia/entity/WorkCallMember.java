package com.rin.sagasia.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** A person's place in the daily call, and whether they're in it (SPEC.md, 12.2 W12). */
@Entity
@Table(name = "work_call_members")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkCallMember {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    @Builder.Default
    private boolean included = true;
}
