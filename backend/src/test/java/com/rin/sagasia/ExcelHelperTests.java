package com.rin.sagasia;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import com.rin.sagasia.util.ExcelHelper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExcelHelperTests {

    @Test
    void testColumnConversions() {
        assertEquals("A", ExcelHelper.getColumnLetter(0));
        assertEquals("Z", ExcelHelper.getColumnLetter(25));
        assertEquals("AA", ExcelHelper.getColumnLetter(26));
        assertEquals("AB", ExcelHelper.getColumnLetter(27));

        assertEquals(0, ExcelHelper.getColumnIndex("A1"));
        assertEquals(25, ExcelHelper.getColumnIndex("Z1"));
        assertEquals(26, ExcelHelper.getColumnIndex("AA10"));
        assertEquals(27, ExcelHelper.getColumnIndex("AB5"));
    }

    @Test
    void testCreateAndReadXlsx() throws Exception {
        List<String> headers = List.of("Name", "Category", "Tier", "Note");
        List<List<String>> rows = List.of(
                List.of("Company A", "Finance", "TIER_1", "Notes with & < > \" ' special chars"),
                List.of("Company B", "Healthcare", "TIER_2", "=SUM(A1:A2)") // Formula trigger
        );

        byte[] xlsxBytes = ExcelHelper.createXlsx("Accounts", headers, rows);
        assertNotNull(xlsxBytes);
        assertTrue(xlsxBytes.length > 0);
        // Verify ZIP magic header
        assertEquals(0x50, xlsxBytes[0]);
        assertEquals(0x4B, xlsxBytes[1]);

        List<List<String>> readRows = ExcelHelper.readSpreadsheet(new ByteArrayInputStream(xlsxBytes), "test.xlsx");
        assertEquals(3, readRows.size());
        assertEquals(List.of("Name", "Category", "Tier", "Note"), readRows.get(0));
        assertEquals("Company A", readRows.get(1).get(0));
        assertEquals("Finance", readRows.get(1).get(1));
        assertEquals("TIER_1", readRows.get(1).get(2));
        assertEquals("Notes with & < > \" ' special chars", readRows.get(1).get(3));

        // Company B formula test
        assertEquals("Company B", readRows.get(2).get(0));
        assertEquals("'=SUM(A1:A2)", readRows.get(2).get(3)); // Sanitized formula
    }

    @Test
    void testCsvReading() throws Exception {
        String csvContent = "\uFEFFName,Tier,Notes\r\n\"Alpha, Inc.\",TIER_1,\"A note with \"\"quotes\"\" and\r\nnewlines\"\r\nBeta,TIER_2,Simple";
        List<List<String>> readRows = ExcelHelper.readSpreadsheet(
                new ByteArrayInputStream(csvContent.getBytes(StandardCharsets.UTF_8)),
                "test.csv"
        );
        assertEquals(3, readRows.size());
        assertEquals(List.of("Name", "Tier", "Notes"), readRows.get(0));
        assertEquals("Alpha, Inc.", readRows.get(1).get(0));
        assertEquals("TIER_1", readRows.get(1).get(1));
        assertTrue(readRows.get(1).get(2).contains("quotes"));
        assertEquals("Beta", readRows.get(2).get(0));
    }
}
