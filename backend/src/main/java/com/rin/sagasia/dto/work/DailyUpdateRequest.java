package com.rin.sagasia.dto.work;

import java.util.List;

public record DailyUpdateRequest(List<UpdateLineInput> done, List<UpdateLineInput> next, String blockers) {
}
