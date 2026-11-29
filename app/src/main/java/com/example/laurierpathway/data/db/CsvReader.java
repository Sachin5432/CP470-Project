package com.example.laurierpathway.data.db;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

/**
 * A small quote-aware CSV reader for the seed files in {@code assets/}.
 *
 * <p>{@code String.split(",")} is not good enough here: program descriptions and the tag
 * column both contain commas inside double quotes, e.g.
 * <pre>MINOR_UX,UX Minor,MINOR,Dept,"Offered through X, built around UX.","DESIGN,TECH",3.0</pre>
 * so the parser has to track whether it is inside quotes. Doubled quotes ("") are an
 * escaped quote character, as in the usual CSV convention.
 *
 * <p>Pure Java - no Android imports - so it is unit-testable on the JVM.
 */
public final class CsvReader {

    private CsvReader() {}

    /**
     * Splits one CSV line into fields. Never returns null. Handles quoted fields,
     * doubled quotes, and empty fields.
     */
    public static List<String> splitCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        if (line == null) return fields;

        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');   // escaped quote
                        i++;
                    } else {
                        inQuotes = false;      // closing quote
                    }
                } else {
                    current.append(c);
                }
            } else {
                if (c == '"') {
                    inQuotes = true;
                } else if (c == ',') {
                    fields.add(current.toString().trim());
                    current.setLength(0);
                } else {
                    current.append(c);
                }
            }
        }
        fields.add(current.toString().trim());
        return fields;
    }

    /**
     * Reads a whole CSV stream, skipping the header row and any blank lines.
     * The stream is closed before returning.
     *
     * @return one list of fields per data row
     */
    public static List<List<String>> readRows(InputStream in) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        if (in == null) return rows;

        BufferedReader reader =
                new BufferedReader(new InputStreamReader(in, Charset.forName("UTF-8")));
        try {
            String line = reader.readLine();   // discard the header
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                rows.add(splitCsvLine(line));
            }
        } finally {
            try {
                reader.close();
            } catch (IOException ignored) {
                // nothing useful to do on a failed close
            }
        }
        return rows;
    }

    /** Field at {@code index}, or "" when the row is short. Keeps callers free of guards. */
    public static String field(List<String> row, int index) {
        if (row == null || index < 0 || index >= row.size()) return "";
        String v = row.get(index);
        return v == null ? "" : v;
    }

    /** Parses a double, falling back to {@code fallback} on anything unparseable. */
    public static double toDouble(String value, double fallback) {
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException | NullPointerException e) {
            return fallback;
        }
    }

    /** Treats "1", "true" and "yes" (any case) as true. */
    public static boolean toBoolean(String value) {
        if (value == null) return false;
        String v = value.trim();
        return v.equals("1") || v.equalsIgnoreCase("true") || v.equalsIgnoreCase("yes");
    }
}
