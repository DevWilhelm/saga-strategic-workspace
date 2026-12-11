package com.rin.sagasia.dto.work;

/** status: UPDATED, NOT_UPDATED or ON_LEAVE (W11). */
public record CallPerson(PersonRef person, String status, LeaveNote leave, DailyUpdateResponse update) {
}
