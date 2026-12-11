package com.rin.sagasia.dto.work;

import com.rin.sagasia.enums.WorkProjectStatus;

import java.util.UUID;

public record WorkProjectRequest(String name, String code, String clientName, UUID accountId,
                                 WorkProjectStatus status, UUID leadId, String description) {
}
