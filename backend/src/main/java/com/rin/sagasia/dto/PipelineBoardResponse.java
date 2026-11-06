package com.rin.sagasia.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Full Pipeline Kanban board response")
public record PipelineBoardResponse(
        List<PipelineColumnResponse> columns
) {}

