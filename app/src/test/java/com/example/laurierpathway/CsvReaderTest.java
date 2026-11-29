package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.example.laurierpathway.data.db.CsvReader;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.util.List;

/** Tests for the quote-aware CSV parsing used by DatabaseSeeder. */
public class CsvReaderTest {

    @Test
    public void splitsPlainFields() {
        List<String> fields = CsvReader.splitCsvLine("CP104,Introduction to Programming,0.5");
        assertEquals(3, fields.size());
        assertEquals("CP104", fields.get(0));
        assertEquals("Introduction to Programming", fields.get(1));
        assertEquals("0.5", fields.get(2));
    }

    @Test
    public void keepsCommasThatSitInsideQuotes() {
        // This is exactly why String.split(",") is not enough: both the description and the
        // tag column contain commas.
        String line = "MINOR_UX,UX Minor,MINOR,Dept,\"Offered through X, built around UX.\","
                    + "\"DESIGN,TECH\",3.0";
        List<String> fields = CsvReader.splitCsvLine(line);
        assertEquals(7, fields.size());
        assertEquals("Offered through X, built around UX.", fields.get(4));
        assertEquals("DESIGN,TECH", fields.get(5));
        assertEquals("3.0", fields.get(6));
    }

    @Test
    public void unescapesDoubledQuotes() {
        List<String> fields = CsvReader.splitCsvLine("a,\"say \"\"hi\"\" now\",b");
        assertEquals(3, fields.size());
        assertEquals("say \"hi\" now", fields.get(1));
    }

    @Test
    public void handlesEmptyFieldsAndEdgeCases() {
        assertEquals(3, CsvReader.splitCsvLine("a,,c").size());
        assertEquals("", CsvReader.splitCsvLine("a,,c").get(1));
        assertTrue(CsvReader.splitCsvLine(null).isEmpty());
        assertEquals(1, CsvReader.splitCsvLine("").size());
        assertEquals(2, CsvReader.splitCsvLine("a,").size());
    }

    @Test
    public void readRowsSkipsTheHeaderAndBlankLines() throws IOException {
        String csv = "code,title,credits\n"
                   + "CP104,Intro,0.5\n"
                   + "\n"
                   + "UX100,Design Thinking,0.5\n";
        List<List<String>> rows = CsvReader.readRows(
                new ByteArrayInputStream(csv.getBytes(Charset.forName("UTF-8"))));
        assertEquals(2, rows.size());
        assertEquals("CP104", rows.get(0).get(0));
        assertEquals("UX100", rows.get(1).get(0));
    }

    @Test
    public void readRowsToleratesANullStream() throws IOException {
        assertTrue(CsvReader.readRows(null).isEmpty());
    }

    @Test
    public void fieldAccessIsSafeOnShortRows() {
        List<String> row = CsvReader.splitCsvLine("a,b");
        assertEquals("a", CsvReader.field(row, 0));
        assertEquals("",  CsvReader.field(row, 5));
        assertEquals("",  CsvReader.field(null, 0));
        assertEquals("",  CsvReader.field(row, -1));
    }

    @Test
    public void numberAndBooleanParsingFallBackSafely() {
        assertEquals(0.5, CsvReader.toDouble("0.5", 9.0), 0.0001);
        assertEquals(9.0, CsvReader.toDouble("abc", 9.0), 0.0001);
        assertEquals(9.0, CsvReader.toDouble("", 9.0), 0.0001);
        assertTrue(CsvReader.toBoolean("1"));
        assertTrue(CsvReader.toBoolean("true"));
        assertTrue(CsvReader.toBoolean("YES"));
        assertTrue(!CsvReader.toBoolean("0"));
        assertTrue(!CsvReader.toBoolean(null));
    }
}
