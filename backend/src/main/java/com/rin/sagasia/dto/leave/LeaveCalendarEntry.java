package com.rin.sagasia.dto.leave;

import com.rin.sagasia.enums.LeaveStatus;
import com.rin.sagasia.enums.LeaveType;
import com.rin.sagasia.enums.PartOfDay;

import java.time.LocalDate;
import java.util.UUID;

/** Who is off, without the reason. */
public record LeaveCalendarEntry(
        UUID requestId,
        UUID userId,
        String userName,
        LeaveType leaveType,
        LocalDate startDate,
        LocalDate endDate,
        PartOfDay partOfDay,
        LeaveStatus status
) {
}
