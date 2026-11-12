package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Field validation error detail")
public record FieldValidationError(
        String field,
        String message
) {}
