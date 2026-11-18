package com.rin.sagasia.util;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;

public final class ExcelHelper {

    private ExcelHelper() {
    }

    public static String getColumnLetter(int colIndex) {
        StringBuilder sb = new StringBuilder();
        int col = colIndex;
        while (col >= 0) {
            sb.insert(0, (char) ('A' + (col % 26)));
            col = (col / 26) - 1;
        }
        return sb.toString();
    }

    /** Column index of a cell reference, or MAX_COLUMNS for references too wide to matter. */
    private static int boundedColumnIndex(String cellRef) {
        int letters = 0;
        while (letters < cellRef.length() && Character.isLetter(cellRef.charAt(letters))) {
            letters++;
        }
        if (letters > 3) {
            return MAX_COLUMNS; // beyond Excel's own limit (XFD); also avoids int overflow
        }
        return getColumnIndex(cellRef);
    }

    public static int getColumnIndex(String cellRef) {
        int col = 0;
        int i = 0;
        while (i < cellRef.length() && Character.isLetter(cellRef.charAt(i))) {
            char ch = Character.toUpperCase(cellRef.charAt(i));
            col = col * 26 + (ch - 'A' + 1);
            i++;
        }
        return col - 1;
    }

    public static String escapeXml(String text) {
        if (text == null) return "";
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&apos;");
                default -> {
                    if (c == 0x9 || c == 0xA || c == 0xD || (c >= 0x20 && c <= 0xD7FF) || (c >= 0xE000 && c <= 0xFFFD)) {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    public static String sanitizeFormula(String val) {
        if (val == null || val.isEmpty()) return "";
        char first = val.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@') {
            return "'" + val;
        }
        return val;
    }

    public static byte[] createXlsx(String sheetName, List<String> headers, List<List<String>> rows) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            // 1. [Content_Types].xml
            zos.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zos.write("""
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                      <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                      <Default Extension="xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                      <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                      <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                      <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                    </Types>
                    """.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            // 2. _rels/.rels
            zos.putNextEntry(new ZipEntry("_rels/.rels"));
            zos.write("""
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                    </Relationships>
                    """.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            // 3. xl/_rels/workbook.xml.rels
            zos.putNextEntry(new ZipEntry("xl/_rels/workbook.xml.rels"));
            zos.write("""
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                      <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
                    </Relationships>
                    """.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            // 4. xl/workbook.xml
            zos.putNextEntry(new ZipEntry("xl/workbook.xml"));
            String safeSheetName = escapeXml(sheetName != null && !sheetName.isBlank() ? sheetName : "Sheet1");
            String workbookXml = String.format("""
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <sheets>
                        <sheet name="%s" sheetId="1" r:id="rId1"/>
                      </sheets>
                    </workbook>
                    """, safeSheetName);
            zos.write(workbookXml.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            // 5. xl/styles.xml
            zos.putNextEntry(new ZipEntry("xl/styles.xml"));
            zos.write("""
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <fonts count="2">
                        <font><name val="Calibri"/><sz val="11"/></font>
                        <font><b/><name val="Calibri"/><sz val="11"/></font>
                      </fonts>
                      <fills count="2">
                        <fill><patternFill patternType="none"/></fill>
                        <fill><patternFill patternType="gray125"/></fill>
                      </fills>
                      <borders count="1">
                        <border><left/><right/><top/><bottom/></border>
                      </borders>
                      <cellStyleXfs count="1">
                        <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
                      </cellStyleXfs>
                      <cellXfs count="2">
                        <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                        <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
                      </cellXfs>
                    </styleSheet>
                    """.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            // 6. xl/worksheets/sheet1.xml
            zos.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
            StringBuilder sheetSb = new StringBuilder();
            sheetSb.append("""
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <sheetData>
                    """);

            int r = 1;
            // Write headers row
            if (headers != null && !headers.isEmpty()) {
                sheetSb.append("    <row r=\"1\">\n");
                for (int c = 0; c < headers.size(); c++) {
                    String colLetter = getColumnLetter(c);
                    String cellRef = colLetter + "1";
                    String text = escapeXml(sanitizeFormula(headers.get(c)));
                    sheetSb.append("      <c r=\"").append(cellRef).append("\" t=\"inlineStr\" s=\"1\"><is><t>").append(text).append("</t></is></c>\n");
                }
                sheetSb.append("    </row>\n");
                r++;
            }

            // Write data rows
            if (rows != null) {
                for (List<String> row : rows) {
                    sheetSb.append("    <row r=\"").append(r).append("\">\n");
                    for (int c = 0; c < row.size(); c++) {
                        String val = row.get(c);
                        if (val != null && !val.isEmpty()) {
                            String colLetter = getColumnLetter(c);
                            String cellRef = colLetter + r;
                            String text = escapeXml(sanitizeFormula(val));
                            sheetSb.append("      <c r=\"").append(cellRef).append("\" t=\"inlineStr\"><is><t>").append(text).append("</t></is></c>\n");
                        }
                    }
                    sheetSb.append("    </row>\n");
                    r++;
                }
            }

            sheetSb.append("""
                      </sheetData>
                    </worksheet>
                    """);
            zos.write(sheetSb.toString().getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        return baos.toByteArray();
    }

    // ---- Limits for reading uploaded spreadsheets ----
    // Uploads come from any signed-in user, so a crafted file must not be able to exhaust memory:
    // an .xlsx is a zip, and a small zip can expand to gigabytes ("zip bomb").

    /** Largest upload read, in bytes (the import's own row limit is far below this). */
    public static final int MAX_FILE_BYTES = 10 * 1024 * 1024;
    /** Largest single part of an .xlsx after decompression. */
    public static final long MAX_ENTRY_BYTES = 20L * 1024 * 1024;
    /** Largest total decompressed size across all parts of an .xlsx. */
    public static final long MAX_TOTAL_INFLATED_BYTES = 60L * 1024 * 1024;
    /** Columns beyond this are ignored (the import templates use about 25). */
    public static final int MAX_COLUMNS = 100;
    /** Data rows read when the caller gives no limit. */
    public static final int DEFAULT_MAX_DATA_ROWS = 10_000;

    public static List<List<String>> readSpreadsheet(InputStream inputStream, String filename) throws Exception {
        return readSpreadsheet(inputStream, filename, DEFAULT_MAX_DATA_ROWS);
    }

    /**
     * Reads the first sheet of an .xlsx, or a CSV/TSV file, as rows of cell text.
     * Returns at most the header row plus maxDataRows + 1 data rows, so a caller checking
     * "more than maxDataRows" still sees the file is too long without it being read in full.
     */
    public static List<List<String>> readSpreadsheet(InputStream inputStream, String filename, int maxDataRows) throws Exception {
        int maxRows = maxDataRows + 2; // header + limit + 1
        byte[] data = readBounded(inputStream, MAX_FILE_BYTES);
        if (filename != null && (filename.toLowerCase().endsWith(".csv") || filename.toLowerCase().endsWith(".tsv"))) {
            return readCsv(new ByteArrayInputStream(data), maxRows);
        }

        // Try reading as XLSX ZIP archive. If not a ZIP, fall back to CSV.
        if (data.length >= 4 && data[0] == 0x50 && data[1] == 0x4B && (data[2] == 0x03 || data[2] == 0x05 || data[2] == 0x07)) {
            return readXlsxBytes(data, maxRows);
        }
        return readCsv(new ByteArrayInputStream(data), maxRows);
    }

    private static byte[] readBounded(InputStream in, int maxBytes) throws IOException {
        byte[] data = in.readNBytes(maxBytes + 1);
        if (data.length > maxBytes) {
            throw new IOException("The file is larger than " + (maxBytes / (1024 * 1024)) + " MB.");
        }
        return data;
    }

    private static List<List<String>> readXlsxBytes(byte[] zipBytes, int maxRows) throws Exception {
        byte[] sharedStringsXml = null;
        String sheetName = null;
        byte[] sheetXml = null;
        long totalInflated = 0;
        byte[] buffer = new byte[8192];

        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                boolean isSharedStrings = name.equals("xl/sharedStrings.xml");
                // Keep only the first worksheet by name (sheet1.xml), not every sheet in the workbook.
                boolean isWantedSheet = name.startsWith("xl/worksheets/sheet")
                        && (sheetName == null || name.compareTo(sheetName) < 0);
                ByteArrayOutputStream kept = (isSharedStrings || isWantedSheet) ? new ByteArrayOutputStream() : null;

                // Every part is read through this loop, so its decompressed size is counted even
                // when it isn't kept: skipping a part still means inflating it.
                long entryBytes = 0;
                int n;
                while ((n = zis.read(buffer)) > 0) {
                    entryBytes += n;
                    totalInflated += n;
                    if (entryBytes > MAX_ENTRY_BYTES || totalInflated > MAX_TOTAL_INFLATED_BYTES) {
                        throw new IOException("The spreadsheet is too large once unpacked.");
                    }
                    if (kept != null) {
                        kept.write(buffer, 0, n);
                    }
                }
                if (isSharedStrings) {
                    sharedStringsXml = kept.toByteArray();
                } else if (isWantedSheet) {
                    sheetName = name;
                    sheetXml = kept.toByteArray();
                }
                zis.closeEntry();
            }
        }

        if (sheetXml == null) {
            return List.of();
        }
        List<String> sharedStrings = sharedStringsXml != null ? parseSharedStrings(sharedStringsXml) : new ArrayList<>();
        return parseWorksheet(sheetXml, sharedStrings, maxRows);
    }

    private static List<String> parseSharedStrings(byte[] xmlBytes) throws Exception {
        List<String> result = new ArrayList<>();
        XMLInputFactory factory = XMLInputFactory.newInstance();
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, Boolean.FALSE);
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, Boolean.FALSE);

        XMLStreamReader reader = factory.createXMLStreamReader(new ByteArrayInputStream(xmlBytes));
        StringBuilder currentStr = null;
        boolean inSi = false;
        boolean inT = false;

        while (reader.hasNext()) {
            int event = reader.next();
            switch (event) {
                case XMLStreamConstants.START_ELEMENT -> {
                    String local = reader.getLocalName();
                    if ("si".equals(local)) {
                        inSi = true;
                        currentStr = new StringBuilder();
                    } else if (inSi && "t".equals(local)) {
                        inT = true;
                    }
                }
                case XMLStreamConstants.CHARACTERS -> {
                    if (inSi && inT && currentStr != null) {
                        currentStr.append(reader.getText());
                    }
                }
                case XMLStreamConstants.END_ELEMENT -> {
                    String local = reader.getLocalName();
                    if ("t".equals(local)) {
                        inT = false;
                    } else if ("si".equals(local)) {
                        inSi = false;
                        result.add(currentStr != null ? currentStr.toString() : "");
                        currentStr = null;
                    }
                }
            }
        }
        reader.close();
        return result;
    }

    private static List<List<String>> parseWorksheet(byte[] xmlBytes, List<String> sharedStrings, int maxRows) throws Exception {
        List<List<String>> rows = new ArrayList<>();
        XMLInputFactory factory = XMLInputFactory.newInstance();
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, Boolean.FALSE);
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, Boolean.FALSE);

        XMLStreamReader reader = factory.createXMLStreamReader(new ByteArrayInputStream(xmlBytes));
        List<String> currentRow = null;
        String cellType = null;
        String cellRef = null;
        StringBuilder cellValue = null;
        boolean inV = false;
        boolean inT = false;

        while (reader.hasNext() && rows.size() < maxRows) {
            int event = reader.next();
            switch (event) {
                case XMLStreamConstants.START_ELEMENT -> {
                    String local = reader.getLocalName();
                    if ("row".equals(local)) {
                        currentRow = new ArrayList<>();
                    } else if ("c".equals(local) && currentRow != null) {
                        cellType = reader.getAttributeValue(null, "t");
                        cellRef = reader.getAttributeValue(null, "r");
                        cellValue = new StringBuilder();
                        inV = false;
                        inT = false;
                    } else if ("v".equals(local)) {
                        inV = true;
                    } else if ("t".equals(local)) {
                        inT = true;
                    }
                }
                case XMLStreamConstants.CHARACTERS -> {
                    if ((inV || inT) && cellValue != null) {
                        cellValue.append(reader.getText());
                    }
                }
                case XMLStreamConstants.END_ELEMENT -> {
                    String local = reader.getLocalName();
                    if ("v".equals(local)) {
                        inV = false;
                    } else if ("t".equals(local)) {
                        inT = false;
                    } else if ("c".equals(local) && currentRow != null) {
                        String text = "";
                        if (cellValue != null) {
                            String raw = cellValue.toString();
                            if ("s".equals(cellType)) {
                                try {
                                    int idx = Integer.parseInt(raw.trim());
                                    if (idx >= 0 && idx < sharedStrings.size()) {
                                        text = sharedStrings.get(idx);
                                    }
                                } catch (NumberFormatException ignored) {
                                }
                            } else {
                                text = raw;
                            }
                        }

                        int targetCol = currentRow.size();
                        if (cellRef != null) {
                            int parsedCol = boundedColumnIndex(cellRef);
                            if (parsedCol >= 0) {
                                targetCol = parsedCol;
                            }
                        }
                        if (targetCol >= MAX_COLUMNS) {
                            // A reference like XFD1 would otherwise pad the row with thousands of empty cells.
                            cellValue = null;
                            cellType = null;
                            cellRef = null;
                            continue;
                        }

                        while (currentRow.size() < targetCol) {
                            currentRow.add("");
                        }
                        if (currentRow.size() == targetCol) {
                            currentRow.add(text);
                        } else {
                            currentRow.set(targetCol, text);
                        }
                        cellValue = null;
                        cellType = null;
                        cellRef = null;
                    } else if ("row".equals(local) && currentRow != null) {
                        boolean hasContent = currentRow.stream().anyMatch(s -> s != null && !s.trim().isEmpty());
                        if (hasContent) {
                            rows.add(currentRow);
                        }
                        currentRow = null;
                    }
                }
            }
        }
        reader.close();
        return rows;
    }

    public static List<List<String>> readCsv(InputStream inputStream) throws IOException {
        return readCsv(inputStream, DEFAULT_MAX_DATA_ROWS + 2);
    }

    /** Reads at most maxRows non-empty records, each cut to MAX_COLUMNS fields. */
    public static List<List<String>> readCsv(InputStream inputStream, int maxRows) throws IOException {
        List<List<String>> records = new ArrayList<>();
        BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        String line;
        boolean firstLine = true;
        char delimiter = ',';

        List<String> currentRecord = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;

        while (records.size() < maxRows && (line = reader.readLine()) != null) {
            if (firstLine) {
                if (!line.isEmpty() && line.charAt(0) == '\uFEFF') {
                    line = line.substring(1);
                }
                int commas = countChars(line, ',');
                int semis = countChars(line, ';');
                int tabs = countChars(line, '\t');
                if (tabs > commas && tabs > semis) {
                    delimiter = '\t';
                } else if (semis > commas && semis > tabs) {
                    delimiter = ';';
                }
                firstLine = false;
            }

            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c == '"') {
                    if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = !inQuotes;
                    }
                } else if (c == delimiter && !inQuotes) {
                    if (currentRecord.size() < MAX_COLUMNS) {
                        currentRecord.add(field.toString());
                    }
                    field.setLength(0);
                } else {
                    field.append(c);
                }
            }

            if (!inQuotes) {
                if (currentRecord.size() < MAX_COLUMNS) {
                    currentRecord.add(field.toString());
                }
                field.setLength(0);
                boolean hasContent = currentRecord.stream().anyMatch(s -> !s.trim().isEmpty());
                if (hasContent) {
                    records.add(new ArrayList<>(currentRecord));
                }
                currentRecord.clear();
            } else {
                field.append("\n");
            }
        }

        if (records.size() < maxRows && (field.length() > 0 || !currentRecord.isEmpty())) {
            if (currentRecord.size() < MAX_COLUMNS) {
                currentRecord.add(field.toString());
            }
            boolean hasContent = currentRecord.stream().anyMatch(s -> !s.trim().isEmpty());
            if (hasContent) {
                records.add(currentRecord);
            }
        }

        return records;
    }

    private static int countChars(String s, char target) {
        int count = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == target) count++;
        }
        return count;
    }
}
