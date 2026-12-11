package com.rin.sagasia.util;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Reads every sheet of an .xlsx with cell positions kept, and writes one sheet with several header rows, merged cells
 * and wrapped text. Used by the Work Plan tracker import and grid export (SPEC.md, 12.2 W17–W18); {@link ExcelHelper}
 * reads only the first sheet and drops positions.
 */
public final class XlsxWorkbook {

    private XlsxWorkbook() {
    }

    /** Columns beyond this are ignored: a stray reference like XFD1 must not create thousands of cells. */
    public static final int MAX_COLUMNS = 200;
    public static final int MAX_ROWS = 2_000;
    public static final int MAX_SHEETS = 60;

    /** A sheet: row number (1-based) → column index (0-based) → text. Empty cells are left out. */
    public record Sheet(String name, SortedMap<Integer, SortedMap<Integer, String>> rows) {
        public String cell(int row, int col) {
            SortedMap<Integer, String> r = rows.get(row);
            return r == null ? null : r.get(col);
        }
    }

    // ------------------------------------------------------------------ reading

    /** All sheets, in the workbook's order. Same size limits as the CRM imports. */
    public static List<Sheet> read(byte[] data) throws IOException {
        if (data.length > ExcelHelper.MAX_FILE_BYTES) {
            throw new IOException("The file is larger than " + (ExcelHelper.MAX_FILE_BYTES / (1024 * 1024)) + " MB.");
        }
        if (data.length < 4 || data[0] != 0x50 || data[1] != 0x4B) {
            throw new IOException("This isn't an .xlsx file.");
        }
        Map<String, byte[]> parts = new HashMap<>();
        long total = 0;
        byte[] buffer = new byte[8192];
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                boolean keep = name.equals("xl/workbook.xml") || name.equals("xl/_rels/workbook.xml.rels")
                        || name.equals("xl/sharedStrings.xml") || (name.startsWith("xl/worksheets/") && name.endsWith(".xml"));
                ByteArrayOutputStream kept = keep ? new ByteArrayOutputStream() : null;
                long entryBytes = 0;
                int n;
                while ((n = zis.read(buffer)) > 0) {
                    entryBytes += n;
                    total += n;
                    if (entryBytes > ExcelHelper.MAX_ENTRY_BYTES || total > ExcelHelper.MAX_TOTAL_INFLATED_BYTES) {
                        throw new IOException("The spreadsheet is too large once unpacked.");
                    }
                    if (kept != null) kept.write(buffer, 0, n);
                }
                if (kept != null) parts.put(name, kept.toByteArray());
                zis.closeEntry();
            }
        }
        if (!parts.containsKey("xl/workbook.xml")) {
            throw new IOException("This isn't an .xlsx file.");
        }
        try {
            List<String> shared = parts.containsKey("xl/sharedStrings.xml") ? sharedStrings(parts.get("xl/sharedStrings.xml")) : List.of();
            Map<String, String> targets = relationships(parts.get("xl/_rels/workbook.xml.rels"));
            List<Sheet> sheets = new ArrayList<>();
            for (String[] s : sheetList(parts.get("xl/workbook.xml"))) {
                if (sheets.size() >= MAX_SHEETS) break;
                String target = targets.get(s[1]);
                if (target == null) continue;
                String path = target.startsWith("/") ? target.substring(1) : "xl/" + target;
                byte[] xml = parts.get(path);
                if (xml != null) sheets.add(new Sheet(s[0], worksheet(xml, shared)));
            }
            return sheets;
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("The spreadsheet couldn't be read.", e);
        }
    }

    private static XMLStreamReader xml(byte[] bytes) throws Exception {
        XMLInputFactory factory = XMLInputFactory.newInstance();
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, Boolean.FALSE);
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, Boolean.FALSE);
        return factory.createXMLStreamReader(new ByteArrayInputStream(bytes));
    }

    /** [name, relationship id] of each sheet, in order. */
    private static List<String[]> sheetList(byte[] workbookXml) throws Exception {
        List<String[]> out = new ArrayList<>();
        XMLStreamReader r = xml(workbookXml);
        while (r.hasNext()) {
            if (r.next() == XMLStreamConstants.START_ELEMENT && "sheet".equals(r.getLocalName())) {
                String rid = null;
                for (int i = 0; i < r.getAttributeCount(); i++) {
                    if ("id".equals(r.getAttributeLocalName(i))) rid = r.getAttributeValue(i);
                }
                out.add(new String[]{r.getAttributeValue(null, "name"), rid});
            }
        }
        r.close();
        return out;
    }

    private static Map<String, String> relationships(byte[] relsXml) throws Exception {
        Map<String, String> out = new HashMap<>();
        if (relsXml == null) return out;
        XMLStreamReader r = xml(relsXml);
        while (r.hasNext()) {
            if (r.next() == XMLStreamConstants.START_ELEMENT && "Relationship".equals(r.getLocalName())) {
                out.put(r.getAttributeValue(null, "Id"), r.getAttributeValue(null, "Target"));
            }
        }
        r.close();
        return out;
    }

    private static List<String> sharedStrings(byte[] bytes) throws Exception {
        List<String> out = new ArrayList<>();
        XMLStreamReader r = xml(bytes);
        StringBuilder current = null;
        boolean inT = false;
        int phonetic = 0;
        while (r.hasNext()) {
            switch (r.next()) {
                case XMLStreamConstants.START_ELEMENT -> {
                    String n = r.getLocalName();
                    if ("si".equals(n)) current = new StringBuilder();
                    else if ("rPh".equals(n)) phonetic++;
                    else if ("t".equals(n) && phonetic == 0) inT = true;
                }
                case XMLStreamConstants.CHARACTERS -> {
                    if (inT && current != null) current.append(r.getText());
                }
                case XMLStreamConstants.END_ELEMENT -> {
                    String n = r.getLocalName();
                    if ("t".equals(n)) inT = false;
                    else if ("rPh".equals(n)) phonetic--;
                    else if ("si".equals(n)) {
                        out.add(current == null ? "" : current.toString());
                        current = null;
                    }
                }
                default -> {
                }
            }
        }
        r.close();
        return out;
    }

    private static SortedMap<Integer, SortedMap<Integer, String>> worksheet(byte[] bytes, List<String> shared) throws Exception {
        SortedMap<Integer, SortedMap<Integer, String>> rows = new TreeMap<>();
        XMLStreamReader r = xml(bytes);
        String type = null;
        String ref = null;
        StringBuilder value = null;
        boolean capture = false;
        int lastRow = 0;
        while (r.hasNext()) {
            switch (r.next()) {
                case XMLStreamConstants.START_ELEMENT -> {
                    String n = r.getLocalName();
                    if ("row".equals(n)) {
                        String rn = r.getAttributeValue(null, "r");
                        lastRow = rn != null ? Integer.parseInt(rn) : lastRow + 1;
                    } else if ("c".equals(n)) {
                        type = r.getAttributeValue(null, "t");
                        ref = r.getAttributeValue(null, "r");
                        value = new StringBuilder();
                    } else if (("v".equals(n) || "t".equals(n)) && value != null) {
                        capture = true;   // a formula's <f> is skipped; its cached result is in <v>
                    }
                }
                case XMLStreamConstants.CHARACTERS -> {
                    if (capture && value != null) value.append(r.getText());
                }
                case XMLStreamConstants.END_ELEMENT -> {
                    String n = r.getLocalName();
                    if ("v".equals(n) || "t".equals(n)) {
                        capture = false;
                    } else if ("c".equals(n) && value != null) {
                        String raw = value.toString();
                        String text = raw;
                        if ("s".equals(type)) {
                            try {
                                int i = Integer.parseInt(raw.trim());
                                text = i >= 0 && i < shared.size() ? shared.get(i) : "";
                            } catch (NumberFormatException e) {
                                text = "";
                            }
                        }
                        int col = ref != null ? ExcelHelper.getColumnIndex(ref) : -1;
                        if (!text.isEmpty() && col >= 0 && col < MAX_COLUMNS && lastRow > 0 && lastRow <= MAX_ROWS) {
                            rows.computeIfAbsent(lastRow, k -> new TreeMap<>()).put(col, text);
                        }
                        value = null;
                        type = null;
                        ref = null;
                    }
                }
                default -> {
                }
            }
        }
        r.close();
        return rows;
    }

    // ------------------------------------------------------------------ writing

    /**
     * One sheet: the first {@code headerRows} rows are bold, every cell wraps and sits at the top; the header rows and
     * the first column stay in place when scrolling. merges are ranges such as "B1:C1"; widths are in characters.
     */
    public static byte[] write(String sheetName, List<List<String>> rows, int headerRows, List<String> merges, List<Integer> widths)
            throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            put(zip, "[Content_Types].xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                      <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                      <Default Extension="xml" ContentType="application/xml"/>
                      <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                      <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                      <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                    </Types>
                    """);
            put(zip, "_rels/.rels", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                    </Relationships>
                    """);
            put(zip, "xl/_rels/workbook.xml.rels", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                      <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
                    </Relationships>
                    """);
            String name = ExcelHelper.escapeXml(sheetName == null || sheetName.isBlank() ? "Sheet1"
                    : sheetName.replaceAll("[\\\\/?*\\[\\]:]", " ").substring(0, Math.min(31, sheetName.length())));
            put(zip, "xl/workbook.xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <sheets><sheet name="%s" sheetId="1" r:id="rId1"/></sheets>
                    </workbook>
                    """.formatted(name));
            put(zip, "xl/styles.xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <fonts count="2">
                        <font><name val="Calibri"/><sz val="10"/></font>
                        <font><b/><name val="Calibri"/><sz val="10"/></font>
                      </fonts>
                      <fills count="3">
                        <fill><patternFill patternType="none"/></fill>
                        <fill><patternFill patternType="gray125"/></fill>
                        <fill><patternFill patternType="solid"><fgColor rgb="FFDCE6F1"/><bgColor indexed="64"/></patternFill></fill>
                      </fills>
                      <borders count="2">
                        <border><left/><right/><top/><bottom/><diagonal/></border>
                        <border><left style="thin"><color rgb="FFBFBFBF"/></left><right style="thin"><color rgb="FFBFBFBF"/></right><top style="thin"><color rgb="FFBFBFBF"/></top><bottom style="thin"><color rgb="FFBFBFBF"/></bottom><diagonal/></border>
                      </borders>
                      <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
                      <cellXfs count="3">
                        <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                        <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>
                        <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
                      </cellXfs>
                    </styleSheet>
                    """);

            StringBuilder sb = new StringBuilder("""
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                    """);
            String topLeft = "B" + (headerRows + 1);
            sb.append("<sheetViews><sheetView workbookViewId=\"0\"><pane xSplit=\"1\" ySplit=\"").append(headerRows)
                    .append("\" topLeftCell=\"").append(topLeft).append("\" activePane=\"bottomRight\" state=\"frozen\"/></sheetView></sheetViews>\n");
            if (widths != null && !widths.isEmpty()) {
                sb.append("<cols>");
                for (int c = 0; c < widths.size(); c++) {
                    sb.append("<col min=\"").append(c + 1).append("\" max=\"").append(c + 1).append("\" width=\"")
                            .append(widths.get(c)).append("\" customWidth=\"1\"/>");
                }
                sb.append("</cols>\n");
            }
            sb.append("<sheetData>\n");
            for (int r = 0; r < rows.size(); r++) {
                List<String> row = rows.get(r);
                int style = r < headerRows ? 2 : 1;
                sb.append("<row r=\"").append(r + 1).append("\">");
                for (int c = 0; c < row.size(); c++) {
                    String v = row.get(c);
                    String cellRef = ExcelHelper.getColumnLetter(c) + (r + 1);
                    if (v == null || v.isEmpty()) {
                        sb.append("<c r=\"").append(cellRef).append("\" s=\"").append(style).append("\"/>");
                    } else {
                        sb.append("<c r=\"").append(cellRef).append("\" t=\"inlineStr\" s=\"").append(style)
                                .append("\"><is><t xml:space=\"preserve\">").append(ExcelHelper.escapeXml(ExcelHelper.sanitizeFormula(v)))
                                .append("</t></is></c>");
                    }
                }
                sb.append("</row>\n");
            }
            sb.append("</sheetData>\n");
            if (merges != null && !merges.isEmpty()) {
                sb.append("<mergeCells count=\"").append(merges.size()).append("\">");
                merges.forEach(m -> sb.append("<mergeCell ref=\"").append(m).append("\"/>"));
                sb.append("</mergeCells>\n");
            }
            sb.append("</worksheet>\n");
            put(zip, "xl/worksheets/sheet1.xml", sb.toString());
        }
        return out.toByteArray();
    }

    private static void put(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
