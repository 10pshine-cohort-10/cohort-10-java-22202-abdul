package com.contactmanager.util;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal RFC 4180 CSV reader/writer plus the escaping used for the
 * label:value entry columns.
 */
public final class CsvUtils {

    private static final String FORMULA_TRIGGERS = "=+-@\t\r\n";

    private CsvUtils() {
    }

    public static List<List<String>> parse(String csv) {
        return parse(csv, Integer.MAX_VALUE);
    }

    public static List<List<String>> parse(String csv, int maxRecords) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        boolean afterClosingQuote = false;
        int index = 0;
        int length = csv.length();

        while (index < length) {
            char current = csv.charAt(index);
            if (inQuotes) {
                if (current == '"') {
                    if (index + 1 < length && csv.charAt(index + 1) == '"') {
                        field.append('"');
                        index += 2;
                    } else {
                        inQuotes = false;
                        afterClosingQuote = true;
                        index++;
                    }
                } else {
                    field.append(current);
                    index++;
                }
            } else if (afterClosingQuote) {
                if (current == ',') {
                    row.add(field.toString());
                    field.setLength(0);
                    afterClosingQuote = false;
                    index++;
                } else if (current == '\r' || current == '\n') {
                    row.add(field.toString());
                    field.setLength(0);
                    addRecord(rows, row, maxRecords);
                    row = new ArrayList<>();
                    afterClosingQuote = false;
                    if (current == '\r' && index + 1 < length && csv.charAt(index + 1) == '\n') {
                        index++;
                    }
                    index++;
                } else {
                    throw new IllegalArgumentException(
                            "Malformed CSV: unexpected character after closing quote");
                }
            } else if (current == '"') {
                if (field.length() == 0) {
                    inQuotes = true;
                    index++;
                } else {
                    throw new IllegalArgumentException(
                            "Malformed CSV: unexpected quote in unquoted field");
                }
            } else if (current == ',') {
                row.add(field.toString());
                field.setLength(0);
                index++;
            } else if (current == '\r' || current == '\n') {
                row.add(field.toString());
                field.setLength(0);
                addRecord(rows, row, maxRecords);
                row = new ArrayList<>();
                if (current == '\r' && index + 1 < length && csv.charAt(index + 1) == '\n') {
                    index++;
                }
                index++;
            } else {
                field.append(current);
                index++;
            }
        }

        if (inQuotes) {
            throw new IllegalArgumentException("Malformed CSV: unterminated quoted field");
        }
        if (field.length() > 0 || !row.isEmpty() || afterClosingQuote) {
            row.add(field.toString());
            addRecord(rows, row, maxRecords);
        }
        return rows;
    }

    private static void addRecord(List<List<String>> rows, List<String> row, int maxRecords) {
        if (rows.size() >= maxRecords) {
            throw new RecordLimitExceededException("CSV exceeds the maximum of " + maxRecords + " records");
        }
        rows.add(row);
    }

    public static class RecordLimitExceededException extends IllegalArgumentException {
        public RecordLimitExceededException(String message) {
            super(message);
        }
    }

    public static void writeRow(Appendable output, List<String> row) throws IOException {
        for (int i = 0; i < row.size(); i++) {
            if (i > 0) {
                output.append(',');
            }
            output.append(escape(row.get(i)));
        }
        output.append("\r\n");
    }

    public static String write(List<List<String>> rows) {
        StringBuilder output = new StringBuilder();
        for (List<String> row : rows) {
            for (int i = 0; i < row.size(); i++) {
                if (i > 0) {
                    output.append(',');
                }
                output.append(escape(row.get(i)));
            }
            output.append("\r\n");
        }
        return output.toString();
    }

    public static String escape(String value) {
        String safe = value == null ? "" : value;
        if (safe.indexOf(',') >= 0 || safe.indexOf('"') >= 0
                || safe.indexOf('\r') >= 0 || safe.indexOf('\n') >= 0) {
            return '"' + safe.replace("\"", "\"\"") + '"';
        }
        return safe;
    }

    public static String sanitizeFormula(String value) {
        if (value == null || value.isEmpty()) {
            return value == null ? "" : value;
        }
        char first = value.charAt(0);
        if (first == '\'' || FORMULA_TRIGGERS.indexOf(first) >= 0) {
            return "'" + value;
        }
        return value;
    }

    public static String unguardFormula(String value) {
        if (value == null || value.length() <= 1 || value.charAt(0) != '\'') {
            return value;
        }
        char second = value.charAt(1);
        if (second == '\'' || FORMULA_TRIGGERS.indexOf(second) >= 0) {
            return value.substring(1);
        }
        return value;
    }

    public static String encodeEntries(List<String[]> entries) {
        StringBuilder output = new StringBuilder();
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) {
                output.append(';');
            }
            String[] entry = entries.get(i);
            output.append(escapeEntry(entry[0])).append(':').append(escapeEntry(entry[1]));
        }
        return output.toString();
    }

    public static List<String[]> decodeEntries(String cell) {
        return decodeEntries(cell, Integer.MAX_VALUE, "too many entries");
    }

    public static List<String[]> decodeEntries(String cell, int maxEntries, String limitMessage) {
        List<String[]> entries = new ArrayList<>();
        if (cell == null || cell.isBlank()) {
            return entries;
        }
        int length = cell.length();
        int partStart = 0;
        int index = 0;
        while (true) {
            if (index >= length) {
                addDecodedEntry(entries, cell.substring(partStart), maxEntries, limitMessage);
                break;
            }
            char current = cell.charAt(index);
            if (current == '\\') {
                index += 2;
            } else if (current == ';') {
                addDecodedEntry(entries, cell.substring(partStart, index), maxEntries, limitMessage);
                partStart = index + 1;
                index++;
            } else {
                index++;
            }
        }
        return entries;
    }

    private static void addDecodedEntry(List<String[]> entries, String part,
                                        int maxEntries, String limitMessage) {
        if (part.isBlank()) {
            return;
        }
        if (entries.size() >= maxEntries) {
            throw new IllegalArgumentException(limitMessage);
        }
        int separator = indexOfUnescaped(part, ':');
        if (separator < 0) {
            throw new IllegalArgumentException("entries must use label:value format");
        }
        entries.add(new String[]{
                unescape(part.substring(0, separator)).trim(),
                unescape(part.substring(separator + 1)).trim()
        });
    }

    private static String escapeEntry(String value) {
        return (value == null ? "" : value)
                .replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(":", "\\:");
    }

    private static int indexOfUnescaped(String value, char target) {
        boolean escaped = false;
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (escaped) {
                escaped = false;
            } else if (character == '\\') {
                escaped = true;
            } else if (character == target) {
                return i;
            }
        }
        return -1;
    }

    private static String unescape(String value) {
        StringBuilder output = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (character == '\\' && i + 1 < value.length()) {
                output.append(value.charAt(++i));
            } else {
                output.append(character);
            }
        }
        return output.toString();
    }
}
