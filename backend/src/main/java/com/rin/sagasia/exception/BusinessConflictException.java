package com.rin.sagasia.exception;

import lombok.Getter;

@Getter
public class BusinessConflictException extends RuntimeException {
    private final String field;
    private final Long affectedAccounts;

    public BusinessConflictException(String message) {
        super(message);
        this.field = null;
        this.affectedAccounts = null;
    }

    public BusinessConflictException(String field, String message) {
        super(message);
        this.field = field;
        this.affectedAccounts = null;
    }

    public BusinessConflictException(String message, Long affectedAccounts) {
        super(message);
        this.field = null;
        this.affectedAccounts = affectedAccounts;
    }
}

