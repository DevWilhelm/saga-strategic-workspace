package com.rin.sagasia.dto.leave;

import com.rin.sagasia.enums.LeaveType;
import com.rin.sagasia.enums.PartOfDay;

import java.time.LocalDate;
import java.util.UUID;

/** Apply for leave, or record sick leave. Also the body of the preview call. */
public record LeaveApplyRequest(
        LeaveType leaveType,
        LocalDate startDate,
        LocalDate endDate,
        PartOfDay partOfDay,
        String reason,
        UUID attachmentFileId
) {
}
