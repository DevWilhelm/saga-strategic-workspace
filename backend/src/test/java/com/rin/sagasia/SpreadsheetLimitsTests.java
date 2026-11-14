package com.rin.sagasia;

import com.rin.sagasia.util.ExcelHelper;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The spreadsheet reader must not let one crafted upload exhaust the server's memory. */
class SpreadsheetLimitsTests {

    private static byte[] zip(String name, byte[] content) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(out)) {
            zos.putNextEntry(new ZipEntry(name));
            zos.write(content);
            zos.closeEntry();
        }
        return out.toByteArray();
    }

    private static byte[] sheet(String rowsXml) {
        return ("<?xml version=\"1.0\" encoding=\"UTF-8\"?><worksheet><sheetData>" + rowsXml + "</sheetData></worksheet>")
                .getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void rejectsAZipBombInsteadOfInflatingIt() throws IOException {
        // ~25 MB of zeros compresses to a few KB, well under the upload limit.
        byte[] bomb = zip("xl/worksheets/sheet1.xml", new byte[25 * 1024 * 1024]);
        assertThat(bomb.length).isLessThan(100 * 1024);

        assertThatThrownBy(() -> ExcelHelper.readSpreadsheet(new ByteArrayInputStream(bomb), "bomb.xlsx"))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("too large");
    }

    @Test
    void rejectsUploadsOverTheSizeLimit() {
        byte[] big = new byte[ExcelHelper.MAX_FILE_BYTES + 1];
        assertThatThrownBy(() -> ExcelHelper.readSpreadsheet(new ByteArrayInputStream(big), "big.csv"))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("larger than");
    }

    @Test
    void ignoresCellsFarToTheRightInsteadOfPaddingTheRow() throws Exception {
        byte[] xlsx = zip("xl/worksheets/sheet1.xml", sheet(
                "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>Name</t></is></c>"
                        + "<c r=\"XFD1\" t=\"inlineStr\"><is><t>far away</t></is></c>"
                        + "<c r=\"ZZZZZZZZ1\" t=\"inlineStr\"><is><t>overflow</t></is></c></row>"));

        List<List<String>> rows = ExcelHelper.readSpreadsheet(new ByteArrayInputStream(xlsx), "wide.xlsx");

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0)).containsExactly("Name");
    }

    @Test
    void stopsReadingJustPastTheRowLimit() throws Exception {
        StringBuilder xml = new StringBuilder();
        for (int r = 1; r <= 2000; r++) {
            xml.append("<row r=\"").append(r).append("\"><c r=\"A").append(r)
                    .append("\" t=\"inlineStr\"><is><t>row ").append(r).append("</t></is></c></row>");
        }
        byte[] xlsx = zip("xl/worksheets/sheet1.xml", sheet(xml.toString()));

        List<List<String>> rows = ExcelHelper.readSpreadsheet(new ByteArrayInputStream(xlsx), "long.xlsx", 500);

        // Header + 500 + 1: enough for the import to say "more than 500", without reading all 2,000.
        assertThat(rows).hasSize(502);
    }

    @Test
    void csvGetsTheSameRowAndColumnLimits() throws Exception {
        StringBuilder csv = new StringBuilder();
        List<String> wide = new ArrayList<>();
        for (int c = 0; c < 300; c++) {
            wide.add("c" + c);
        }
        csv.append(String.join(",", wide)).append("\n");
        for (int r = 0; r < 1000; r++) {
            csv.append("value").append(r).append("\n");
        }

        List<List<String>> rows = ExcelHelper.readSpreadsheet(
                new ByteArrayInputStream(csv.toString().getBytes(StandardCharsets.UTF_8)), "data.csv", 500);

        assertThat(rows).hasSize(502);
        assertThat(rows.get(0)).hasSize(ExcelHelper.MAX_COLUMNS);
    }

    @Test
    void keepsOnlyTheFirstSheet() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(out)) {
            zos.putNextEntry(new ZipEntry("xl/worksheets/sheet2.xml"));
            zos.write(sheet("<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>second</t></is></c></row>"));
            zos.closeEntry();
            zos.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
            zos.write(sheet("<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>first</t></is></c></row>"));
            zos.closeEntry();
        }

        List<List<String>> rows = ExcelHelper.readSpreadsheet(new ByteArrayInputStream(out.toByteArray()), "two.xlsx");

        assertThat(rows.get(0)).containsExactly("first");
    }
}
