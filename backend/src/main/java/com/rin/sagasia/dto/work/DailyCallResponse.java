package com.rin.sagasia.dto.work;

import java.time.LocalDate;
import java.util.List;

public record DailyCallResponse(LocalDate date, boolean workingDay, String holidayName, List<CallPerson> people,
                                LocalDate previousWorkingDay, LocalDate nextWorkingDay) {
}
