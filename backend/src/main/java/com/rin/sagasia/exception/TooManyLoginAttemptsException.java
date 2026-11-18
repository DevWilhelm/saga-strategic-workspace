package com.rin.sagasia.exception;

import lombok.Getter;

/** Too many failed sign-ins for this account or IP; answered with 429 and Retry-After. */
@Getter
public class TooManyLoginAttemptsException extends RuntimeException {

    private final long retryAfterSeconds;

    public TooManyLoginAttemptsException(long retryAfterSeconds) {
        super("Too many failed sign-in attempts. Try again in " + Math.max(1, (retryAfterSeconds + 59) / 60) + " minute(s).");
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
