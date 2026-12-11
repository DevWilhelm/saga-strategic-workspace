package com.rin.sagasia.dto.work;

import java.util.UUID;

public record UpdateLineInput(String text, UUID projectId, UUID taskId) {
}
