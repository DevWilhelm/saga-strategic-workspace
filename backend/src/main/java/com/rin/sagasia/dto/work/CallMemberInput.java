package com.rin.sagasia.dto.work;

import java.util.UUID;

public record CallMemberInput(UUID userId, boolean included) {
}
