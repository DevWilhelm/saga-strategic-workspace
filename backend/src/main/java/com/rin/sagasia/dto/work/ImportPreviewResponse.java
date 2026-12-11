package com.rin.sagasia.dto.work;

import java.time.LocalDate;
import java.util.List;

/** What a tracker file holds, with a suggested user for each name (W17). */
public record ImportPreviewResponse(List<String> sheets, LocalDate from, LocalDate to, int days, int cells,
                                    List<ImportPerson> people) {

    public record ImportPerson(String name, int cells, java.util.UUID suggestedUserId, String suggestedUserName) {
    }
}
