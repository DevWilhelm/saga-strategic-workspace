package com.rin.sagasia.dto.work;

import java.time.LocalDate;

/** My Day for one date: the update (null if none yet), and the latest earlier update for "yesterday's plan" (W5). */
public record MyDayResponse(LocalDate date, boolean workingDay, String holidayName, LeaveNote leave,
                            DailyUpdateResponse update, DailyUpdateResponse previous) {
}
