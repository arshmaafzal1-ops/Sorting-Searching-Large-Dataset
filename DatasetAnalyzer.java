import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/**
 * Inspects the dataset: number of rows/columns, which columns are integer / decimal /
 * text, missing values, duplicate rows, min/max, and recommends a column for sorting.
 */
public final class DatasetAnalyzer {
    private DatasetAnalyzer() {}

    public static final class ColumnInfo {
        public final String name;
        public final int index;
        public long missing;
        public boolean allInteger = true;   // every non-missing value is an integer
        public boolean allNumeric = true;   // every non-missing value is integer or decimal
        public long nonMissing;
        public long min = Long.MAX_VALUE;
        public long max = Long.MIN_VALUE;
        public double dMin = Double.POSITIVE_INFINITY;
        public double dMax = Double.NEGATIVE_INFINITY;
        public HashSet<Long> distinct = new HashSet<>();
        public boolean sortedAscending = true;
        long previous = Long.MIN_VALUE;
        public long distinctCount;

        ColumnInfo(String name, int index) {
            this.name = name;
            this.index = index;
        }

        public boolean isInteger() { return allInteger && nonMissing > 0; }
        public boolean isDecimal() { return !allInteger && allNumeric && nonMissing > 0; }
        public String type() { return isInteger() ? "integer" : isDecimal() ? "decimal" : "text"; }
    }

    public static final class Report {
        public long rows;
        public int columns;
        public long malformedRows;
        public long duplicateRows;
        public long totalMissing;
        public List<ColumnInfo> info = new ArrayList<>();
        public ColumnInfo recommended;
    }

    public static Report analyze(CSVReader.RawData raw) {
        Report rep = new Report();
        int nCols = raw.columns.length;
        rep.columns = nCols;
        rep.rows = raw.lines.size();
        for (int c = 0; c < nCols; c++) {
            rep.info.add(new ColumnInfo(raw.columns[c], c));
        }
        HashSet<String> seen = new HashSet<>(Math.max(16, (int) (rep.rows * 1.4)));
        for (String line : raw.lines) {
            if (!seen.add(line)) {
                rep.duplicateRows++;
            }
            String[] f = CSVReader.splitLine(line);
            if (f.length != nCols) {
                rep.malformedRows++;
            }
            for (int c = 0; c < nCols; c++) {
                ColumnInfo ci = rep.info.get(c);
                String v = c < f.length ? f[c].trim() : "";
                if (isMissing(v)) {
                    ci.missing++;
                    rep.totalMissing++;
                    continue;
                }
                ci.nonMissing++;
                if (ci.allInteger) {
                    if (isInteger(v)) {
                        long x = Long.parseLong(v);
                        if (x < ci.min) ci.min = x;
                        if (x > ci.max) ci.max = x;
                        if (x < ci.previous) ci.sortedAscending = false;
                        ci.previous = x;
                        ci.distinct.add(x);
                        double d = x;
                        if (d < ci.dMin) ci.dMin = d;
                        if (d > ci.dMax) ci.dMax = d;
                        continue;
                    }
                    ci.allInteger = false;
                    ci.distinct = null; // free memory, not needed any more
                }
                if (ci.allNumeric) {
                    if (isDecimal(v)) {
                        double d = Double.parseDouble(v);
                        if (d < ci.dMin) ci.dMin = d;
                        if (d > ci.dMax) ci.dMax = d;
                    } else {
                        ci.allNumeric = false;
                    }
                }
            }
        }
        // Recommend: integer column, no missing values, not already sorted, most distinct values.
        for (ColumnInfo ci : rep.info) {
            if (ci.isInteger()) {
                ci.distinctCount = ci.distinct.size();
            }
        }
        for (ColumnInfo ci : rep.info) {
            if (ci.isInteger() && ci.missing == 0 && !ci.sortedAscending) {
                if (rep.recommended == null || ci.distinctCount > rep.recommended.distinctCount) {
                    rep.recommended = ci;
                }
            }
        }
        for (ColumnInfo ci : rep.info) {
            ci.distinct = null; // release the big sets
        }
        return rep;
    }

    static boolean isMissing(String v) {
        if (v.isEmpty()) return true;
        String u = v.toLowerCase(Locale.ROOT);
        return u.equals("na") || u.equals("n/a") || u.equals("null") || u.equals("nan") || u.equals("none");
    }

    static boolean isInteger(String v) {
        int n = v.length();
        int i = 0;
        if (n > 0 && (v.charAt(0) == '-' || v.charAt(0) == '+')) i++;
        if (i >= n || n - i > 18) return false;
        for (; i < n; i++) {
            char c = v.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    static boolean isDecimal(String v) {
        int n = v.length();
        int i = 0;
        if (n > 0 && (v.charAt(0) == '-' || v.charAt(0) == '+')) i++;
        boolean dot = false;
        boolean digit = false;
        for (; i < n; i++) {
            char c = v.charAt(i);
            if (c >= '0' && c <= '9') {
                digit = true;
            } else if (c == '.' && !dot) {
                dot = true;
            } else {
                return false;
            }
        }
        return digit;
    }

    public static String sha256(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[1 << 16];
            int r;
            while ((r = in.read(buf)) > 0) {
                md.update(buf, 0, r);
            }
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    /** Human readable summary (also saved as results/dataset_summary.txt). */
    public static String format(Report rep, Path file, String sha, ColumnInfo chosen, int workingN) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("DATASET SUMMARY\n");
        sb.append("===============\n");
        sb.append("File             : ").append(file.getFileName()).append('\n');
        sb.append(String.format("File size        : %,d bytes (%.1f MB)%n", Files.size(file), Files.size(file) / 1048576.0));
        sb.append("SHA-256          : ").append(sha).append('\n');
        sb.append(String.format("Data rows        : %,d (header not counted)%n", rep.rows));
        sb.append("Columns          : ").append(rep.columns).append('\n');
        sb.append(String.format("Malformed rows   : %,d (wrong number of fields)%n", rep.malformedRows));
        sb.append(String.format("Missing values   : %,d (all columns together)%n", rep.totalMissing));
        sb.append(String.format("Duplicate rows   : %,d (identical complete lines)%n", rep.duplicateRows));
        boolean ok = rep.rows > 100_000;
        sb.append("Requirement >100,000 rows : ").append(ok ? "SATISFIED" : "NOT SATISFIED").append('\n');
        sb.append('\n');
        sb.append(String.format("%-22s %-8s %10s %20s %20s %s%n", "Column", "Type", "Missing", "Min", "Max", "Notes"));
        sb.append("-".repeat(100)).append('\n');
        for (ColumnInfo ci : rep.info) {
            String mn = "-";
            String mx = "-";
            String note = "";
            if (ci.isInteger()) {
                mn = String.format("%,d", ci.min);
                mx = String.format("%,d", ci.max);
                note = String.format("%,d distinct", ci.distinctCount);
                if (ci.sortedAscending) note += ", already sorted";
            } else if (ci.isDecimal()) {
                mn = String.format("%,.2f", ci.dMin);
                mx = String.format("%,.2f", ci.dMax);
            }
            sb.append(String.format("%-22s %-8s %,10d %20s %20s %s%n", ci.name, ci.type(), ci.missing, mn, mx, note));
        }
        sb.append('\n');
        sb.append("Integer columns usable for sorting: ");
        StringBuilder ints = new StringBuilder();
        for (ColumnInfo ci : rep.info) {
            if (ci.isInteger()) {
                if (ints.length() > 0) ints.append(", ");
                ints.append(ci.name);
            }
        }
        sb.append(ints.length() == 0 ? "NONE" : ints).append('\n');
        if (chosen != null) {
            sb.append("Selected sort/search column        : ").append(chosen.name).append('\n');
            sb.append(String.format("Records currently used             : %,d%n", workingN));
        }
        return sb.toString();
    }
}
