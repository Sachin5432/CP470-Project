package com.example.laurierpathway.data.db;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads the CSV files in assets/.
 *
 * We cannot just use line.split(",") because some fields have commas inside quotes:
 *   MINOR_UX,UX Minor,MINOR,Dept,"Offered through X, built around UX.","DESIGN,TECH",3.0
 * So the reader keeps track of whether it is inside quotes.
 * Two quotes in a row ("") inside a quoted field mean one quote character.
 */
public final class CsvReader {

    private CsvReader() {
        // Only static methods, so no objects are needed.
    }

    /** Splits one CSV line into its fields. Never returns null. */
    public static List<String> splitCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        if (line == null) {
            return fields;
        }

        String current = "";
        boolean insideQuotes = false;

        int i = 0;
        while (i < line.length()) {
            char c = line.charAt(i);

            if (insideQuotes) {
                if (c == '"') {
                    boolean nextIsQuote = i + 1 < line.length() && line.charAt(i + 1) == '"';
                    if (nextIsQuote) {
                        current = current + '"';   // "" means one quote character
                        i++;                       // skip the second quote
                    } else {
                        insideQuotes = false;      // the closing quote
                    }
                } else {
                    current = current + c;
                }
            } else {
                if (c == '"') {
                    insideQuotes = true;           // the opening quote
                } else if (c == ',') {
                    fields.add(current.trim());    // end of a field
                    current = "";
                } else {
                    current = current + c;
                }
            }
            i++;
        }

        fields.add(current.trim());   // the last field
        return fields;
    }

    /**
     * Reads a whole CSV file. The first line (the header) and blank lines are skipped.
     * The file is closed at the end.
     *
     * @return one list of fields for each row
     */
    public static List<List<String>> readRows(InputStream in) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        if (in == null) {
            return rows;
        }

        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        try {
            reader.readLine();   // skip the header line

            String line = reader.readLine();
            while (line != null) {
                if (!line.trim().isEmpty()) {
                    rows.add(splitCsvLine(line));
                }
                line = reader.readLine();
            }
        } finally {
            reader.close();
        }
        return rows;
    }

    /** The field at a position in a row, or "" if the row is too short. */
    public static String field(List<String> row, int index) {
        if (row == null || index < 0 || index >= row.size()) {
            return "";
        }
        String value = row.get(index);
        if (value == null) {
            return "";
        }
        return value;
    }

    /** Turns text into a number, or returns fallback if it is not a number. */
    public static double toDouble(String value, double fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** True for "1", "true" or "yes" (any case). */
    public static boolean toBoolean(String value) {
        if (value == null) {
            return false;
        }
        String text = value.trim();
        return text.equals("1") || text.equalsIgnoreCase("true") || text.equalsIgnoreCase("yes");
    }
}
