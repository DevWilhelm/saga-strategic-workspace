package com.rin.sagasia.dto.work;

import java.util.UUID;

public record CallMemberResponse(UUID userId, String name, boolean included, boolean crmAccess) {
}
