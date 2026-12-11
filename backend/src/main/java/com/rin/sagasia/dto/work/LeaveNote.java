package com.rin.sagasia.dto.work;

import com.rin.sagasia.enums.LeaveType;
import com.rin.sagasia.enums.PartOfDay;

/** Approved or recorded leave on a day: the type and part only, never the reason (W8). */
public record LeaveNote(LeaveType type, PartOfDay part) {
}
