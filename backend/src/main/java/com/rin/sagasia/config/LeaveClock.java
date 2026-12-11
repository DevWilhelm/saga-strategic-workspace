package com.rin.sagasia.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * "Today" for the leave rules, in the company's time zone (Asia/Bangkok unless app.leave.time-zone says
 * otherwise), so a request made at 06:00 Bangkok time isn't treated as yesterday's. Tests replace it with a
 * fixed date.
 */
@Component
public class LeaveClock {

    private final Clock clock;

    @Autowired
    public LeaveClock(@Value("${app.leave.time-zone:Asia/Bangkok}") String zone) {
        this(Clock.system(ZoneId.of(zone)));
    }

    public LeaveClock(Clock clock) {
        this.clock = clock;
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public Instant now() {
        return Instant.now(clock);
    }
}
