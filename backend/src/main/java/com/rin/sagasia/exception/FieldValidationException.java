package com.rin.sagasia.exception;

import lombok.Getter;

import java.util.List;
import java.util.Map;

@Getter
public class FieldValidationException extends RuntimeException {
    private final String field;
    private final List<Map<String, String>> errors;

    public FieldValidationException(String field, String message) {
        super(message);
        this.field = field;
        this.errors = List.of(Map.of("field", field, "message", message));
    }

    public FieldValidationException(List<Map<String, String>> errors) {
        super(errors.isEmpty() ? "Validation failed" : errors.get(0).get("message"));
        this.field = errors.isEmpty() ? null : errors.get(0).get("field");
        this.errors = errors;
    }
}
