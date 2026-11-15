package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record PhotoResponse(
        @Schema(description = "URL of the uploaded profile photo", example = "/api/files/123/view")
        String photoUrl
) {}
