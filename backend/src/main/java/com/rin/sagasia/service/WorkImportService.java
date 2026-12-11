package com.rin.sagasia.service;

import com.rin.sagasia.dto.work.ImportPreviewResponse;
import com.rin.sagasia.dto.work.ImportResultResponse;
import com.rin.sagasia.security.UserPrincipal;

import java.util.Map;
import java.util.UUID;

/** One-time import of the Excel daily-call tracker (SPEC.md, 12.2 W17). Super Admins only. */
public interface WorkImportService {

    ImportPreviewResponse preview(byte[] file, UserPrincipal actor);

    /** mapping: name in the file → user; names left out (or null) are skipped. */
    ImportResultResponse run(byte[] file, Map<String, UUID> mapping, UserPrincipal actor);
}
