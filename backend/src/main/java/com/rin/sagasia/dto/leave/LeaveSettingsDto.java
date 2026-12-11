package com.rin.sagasia.dto.leave;

import java.util.UUID;

/**
 * The numbers the leave rules use, and the two approvers (SPEC.md, section 9). Read by everyone; changed by
 * Super Admins. An approver id left empty falls back to the default email in application.properties.
 */
public record LeaveSettingsDto(
        Integer personalDays,
        Integer annualDays,
        Integer annualWaitMonthsAfterProbation,
        Integer noticeWorkingDays,
        Integer sickBackdateDays,
        UUID firstApproverId,
        String firstApproverName,
        UUID finalApproverId,
        String finalApproverName
) {
}
