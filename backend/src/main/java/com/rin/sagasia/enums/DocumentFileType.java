package com.rin.sagasia.enums;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The kinds of file the Documents module accepts (SPEC.md, section 11, E5), worked out from the extension. */
public enum DocumentFileType {
    PDF, WORD, EXCEL, POWERPOINT, IMAGE, TEXT, ZIP;

    private static final Map<String, DocumentFileType> BY_EXTENSION = Map.ofEntries(
            Map.entry("pdf", PDF),
            Map.entry("doc", WORD), Map.entry("docx", WORD),
            Map.entry("xls", EXCEL), Map.entry("xlsx", EXCEL), Map.entry("csv", EXCEL),
            Map.entry("ppt", POWERPOINT), Map.entry("pptx", POWERPOINT),
            Map.entry("png", IMAGE), Map.entry("jpg", IMAGE), Map.entry("jpeg", IMAGE), Map.entry("gif", IMAGE), Map.entry("webp", IMAGE),
            Map.entry("txt", TEXT),
            Map.entry("zip", ZIP));

    /** Types the browser can show safely (E7); the rest download. */
    public static final Set<DocumentFileType> PREVIEWABLE = Set.of(PDF, IMAGE);

    /** null when the extension isn't allowed. */
    public static DocumentFileType fromFileName(String fileName) {
        if (fileName == null) {
            return null;
        }
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? null : BY_EXTENSION.get(fileName.substring(dot + 1).toLowerCase(Locale.ROOT));
    }
}
