package com.rin.sagasia.dto.document;

import com.rin.sagasia.enums.DocumentVisibility;

import java.util.List;

/** Edit a document's details (PATCH). Upload sends the same fields as form parts. */
public record DocumentDetailsRequest(
        String title,
        String description,
        String project,
        List<String> tags,
        DocumentVisibility visibility
) {
}
