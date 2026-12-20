import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

/**
 * Reads the CSV file.
 *
 * Files are read and written as ISO-8859-1 (Latin-1). That charset maps every byte to
 * exactly one character, so the data is copied byte-for-byte (nothing can be
 * corrupted) and uses less memory than UTF-16 strings. For this dataset (pure ASCII)
 * there is no visible difference.
 *
 * The parser understands quoted fields ("a,b") but expects every record to be on a
 * single line (true for this dataset).
 */
public final class CSVReader {
    private CSVReader() {}

    /** Header + raw data lines exactly as found in the file. */
    public static final class RawData {
        public final String header;
        public final String[] columns;
        public final ArrayList<String> lines;

        RawData(String header, String[] columns, ArrayList<String> lines) {
            this.header = header;
            this.columns = columns;
            this.lines = lines;
        }

        public int columnIndex(String name) {
            for (int i = 0; i < columns.length; i++) {
                if (columns[i].equalsIgnoreCase(name)) {
                    return i;
                }
            }
            return -1;
        }
    }

    /** Reads the header and all data lines (blank lines are skipped). */
    public static RawData readRaw(Path file, boolean showProgress) throws IOException {
        ArrayList<String> lines = new ArrayList<>();
        String header;
        try (BufferedReader br = Files.newBufferedReader(file, StandardCharsets.ISO_8859_1)) {
            header = br.readLine();
            if (header == null) {
                throw new IOException("The file is empty: " + file);
            }
            if (header.startsWith("\uFEFF") || header.startsWith("\u00EF\u00BB\u00BF")) {
                header = header.startsWith("\uFEFF") ? header.substring(1) : header.substring(3);
            }
            String line;
            int count = 0;
            while ((line = br.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                lines.add(line);
                count++;
                if (showProgress && count % 250_000 == 0) {
                    System.out.println("  ... read " + String.format("%,d", count) + " records");
                }
            }
        }
        String[] columns = splitLine(header);
        for (int i = 0; i < columns.length; i++) {
            columns[i] = columns[i].trim();
        }
        return new RawData(header, columns, lines);
    }

    /** Converts raw lines to records using the integer column at columnIndex. */
    public static DatasetRecord[] buildRecords(RawData raw, int columnIndex) {
        int n = raw.lines.size();
        DatasetRecord[] records = new DatasetRecord[n];
        for (int i = 0; i < n; i++) {
            String line = raw.lines.get(i);
            records[i] = new DatasetRecord(parseKey(fieldAt(line, columnIndex), i + 2), i, line);
        }
        return records;
    }

    /** Result of reading an (already sorted) output file. */
    public static final class Loaded {
        public final String header;
        public final DatasetRecord[] records;

        Loaded(String header, DatasetRecord[] records) {
            this.header = header;
            this.records = records;
        }
    }

    /** Reads a whole CSV file straight into records (used by Binary Search). */
    public static Loaded readRecords(Path file, String keyColumnName) throws IOException {
        RawData raw = readRaw(file, false);
        int idx = raw.columnIndex(keyColumnName);
        if (idx < 0) {
            throw new IOException("Column '" + keyColumnName + "' not found in " + file.getFileName());
        }
        return new Loaded(raw.header, buildRecords(raw, idx));
    }

    private static long parseKey(String text, int fileLineNumber) {
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Line " + fileLineNumber
                    + ": the selected column does not contain an integer (found '" + text + "').");
        }
    }

    /** Returns the text of one field without splitting the whole line. */
    public static String fieldAt(String line, int index) {
        int field = 0;
        int i = 0;
        int n = line.length();
        while (i <= n) {
            StringBuilder sb = null;
            int start = i;
            if (i < n && line.charAt(i) == '"') {            // quoted field
                sb = new StringBuilder();
                i++;
                while (i < n) {
                    char c = line.charAt(i);
                    if (c == '"') {
                        if (i + 1 < n && line.charAt(i + 1) == '"') {
                            sb.append('"');
                            i += 2;
                            continue;
                        }
                        i++;
                        break;
                    }
                    sb.append(c);
                    i++;
                }
                while (i < n && line.charAt(i) != ',') {
                    i++;
                }
            } else {                                         // plain field
                while (i < n && line.charAt(i) != ',') {
                    i++;
                }
            }
            if (field == index) {
                return sb != null ? sb.toString() : line.substring(start, i);
            }
            field++;
            i++; // skip the comma
        }
        return "";
    }

    /** Splits a CSV line into all of its fields (quote aware). */
    public static String[] splitLine(String line) {
        ArrayList<String> out = new ArrayList<>();
        int n = line.length();
        int i = 0;
        while (i <= n) {
            if (i < n && line.charAt(i) == '"') {
                StringBuilder sb = new StringBuilder();
                i++;
                while (i < n) {
                    char c = line.charAt(i);
                    if (c == '"') {
                        if (i + 1 < n && line.charAt(i + 1) == '"') {
                            sb.append('"');
                            i += 2;
                            continue;
                        }
                        i++;
                        break;
                    }
                    sb.append(c);
                    i++;
                }
                while (i < n && line.charAt(i) != ',') {
                    i++;
                }
                out.add(sb.toString());
            } else {
                int start = i;
                while (i < n && line.charAt(i) != ',') {
                    i++;
                }
                out.add(line.substring(start, i));
            }
            i++;
        }
        return out.toArray(new String[0]);
    }
}
