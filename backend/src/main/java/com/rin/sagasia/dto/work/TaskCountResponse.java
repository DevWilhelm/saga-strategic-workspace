package com.rin.sagasia.dto.work;

/** The signed-in person's open tasks: the menu badge shows overdue + dueToday (W16). */
public record TaskCountResponse(long overdue, long dueToday, long open) {
}
