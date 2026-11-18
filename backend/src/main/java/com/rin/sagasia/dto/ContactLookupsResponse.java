package com.rin.sagasia.dto;

import java.util.List;

public record ContactLookupsResponse(
        List<String> countries,
        List<String> departments
) {
}
