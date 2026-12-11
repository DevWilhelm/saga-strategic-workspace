package com.rin.sagasia.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/** One numeric leave setting, such as PERSONAL_DAYS = 3. Missing keys fall back to the policy defaults. */
@Entity
@Table(name = "leave_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveSetting {

    public static final String PERSONAL_DAYS = "PERSONAL_DAYS";
    public static final String ANNUAL_DAYS = "ANNUAL_DAYS";
    public static final String ANNUAL_WAIT_MONTHS_AFTER_PROBATION = "ANNUAL_WAIT_MONTHS_AFTER_PROBATION";
    public static final String NOTICE_WORKING_DAYS = "NOTICE_WORKING_DAYS";
    public static final String SICK_BACKDATE_DAYS = "SICK_BACKDATE_DAYS";

    @Id
    @Column(name = "setting_key", length = 60)
    private String settingKey;

    @Column(name = "setting_value", nullable = false)
    private Integer settingValue;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
