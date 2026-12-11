package com.rin.sagasia.dto.work;

import com.rin.sagasia.enums.WorkProjectStatus;

import java.util.UUID;

public record ProjectRef(UUID id, String name, String code, WorkProjectStatus status) {
}
