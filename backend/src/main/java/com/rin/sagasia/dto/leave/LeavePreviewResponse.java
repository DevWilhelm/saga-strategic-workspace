package com.rin.sagasia.dto.leave;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * What a request would use, without saving it. errors are the same messages applying would give;
 * warnings (such as short notice) don't stop the request.
 */
public record LeavePreviewResponse(
        BigDecimal workingDays,
        List<PublicHolidayResponse> holidaysInRange,
        BigDecimal remainingBefore,
        BigDecimal remainingAfter,
        List<String> warnings,
        List<Map<String, String>> errors
) {
}
