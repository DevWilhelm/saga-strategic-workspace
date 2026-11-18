package com.rin.sagasia.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Payload for importing contacts")
public record ContactImportPayload(
        String mode,
        String duplicatePolicy,
        List<CreateContactRequest> contacts
) {}
