import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs the sorting algorithms, measures them with System.nanoTime(), verifies the
 * result, writes the sorted files and the results CSV, and prints the comparison.
 *
 * What is timed: ONLY the call  sorter.sort(copy).
 * NOT timed: reading the CSV, copying the master array, verification, writing the file.
 */
public final class PerformanceAnalyzer {
    private PerformanceAnalyzer() {}

    public static final String SORT_HEADER =
            "timestamp,algorithm,column,records,run,time_ns,time_ms,time_seconds,verified";
    public static final String SEARCH_HEADER =
            "timestamp,method,column,records,search_value,found,occurrences,first_position,"
                    + "comparisons,time_incl_file_read_ns,search_only_ns,tree_build_ns,tree_height,source";

    /** Description of one sorting algorithm. */
    public static final class Algo {
        public final String name;
        public final String fileName;
        public final Sorter sorter;
        public final boolean slow;       // O(n^2) algorithm
        public final String complexity;

        Algo(String name, String fileName, Sorter sorter, boolean slow, String complexity) {
            this.name = name;
            this.fileName = fileName;
            this.sorter = sorter;
            this.slow = slow;
            this.complexity = complexity;
        }
    }

    public static final Algo[] ALGOS = {
        new Algo("Bubble Sort", "bubble_sorted.csv", BubbleSort::sort, true, "O(n^2)"),
        new Algo("Selection Sort", "selection_sorted.csv", SelectionSort::sort, true, "O(n^2)"),
        new Algo("Insertion Sort", "insertion_sorted.csv", InsertionSort::sort, true, "O(n^2)"),
        new Algo("Merge Sort", "merge_sorted.csv", MergeSort::sort, false, "O(n log n)"),
        new Algo("Quick Sort", "quick_sorted.csv", QuickSort::sort, false, "O(n log n) average"),
        new Algo("Heap Sort", "heap_sorted.csv", HeapSort::sort, false, "O(n log n)"),
    };

    // ------------------------------------------------------------------ formatting

    public static String now() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    public static String formatTime(long ns) {
        if (ns < 1_000_000L) {
            return String.format("%,d ns (%.6f ms)", ns, ns / 1e6);
        }
        if (ns < 1_000_000_000L) {
            return String.format("%,d ns (%.3f ms)", ns, ns / 1e6);
        }
        if (ns < 60_000_000_000L) {
            return String.format("%,d ns (%.3f s)", ns, ns / 1e9);
        }
        long s = ns / 1_000_000_000L;
        return String.format("%,d ns (%.3f s = %d min %d s)", ns, ns / 1e9, s / 60, s % 60);
    }

    // ------------------------------------------------------------------ verification

    /**
     * Checks that 'sorted' is a correct ascending ordering of the records in 'master':
     * same length, every original record appears exactly once with its complete line
     * unchanged, and keys are in ascending order. Returns null if OK, else a message.
     */
    public static String verifySorted(DatasetRecord[] sorted, DatasetRecord[] master) {
        if (sorted.length != master.length) {
            return "record count differs: " + sorted.length + " instead of " + master.length;
        }
        boolean[] seen = new boolean[master.length];
        for (int i = 0; i < sorted.length; i++) {
            DatasetRecord r = sorted[i];
            if (r.rowNumber < 0 || r.rowNumber >= master.length || seen[r.rowNumber]) {
                return "record at position " + i + " is missing/duplicated";
            }
            seen[r.rowNumber] = true;
            if (r.line != master[r.rowNumber].line || r.key != master[r.rowNumber].key) {
                return "record content changed at position " + i;
            }
            if (i > 0 && sorted[i - 1].key > r.key) {
                return "not ascending at position " + i;
            }
        }
        return null;
    }

    /** True if the master array still has its original order (it is never passed to a sorter). */
    public static boolean masterUnchanged(DatasetRecord[] master) {
        for (int i = 0; i < master.length; i++) {
            if (master[i].rowNumber != i) {
                return false;
            }
        }
        return true;
    }

    /** Re-reads a written file and compares header and every line with the in-memory result. */
    public static String verifyFile(Path file, String header, DatasetRecord[] sorted) throws IOException {
        try (BufferedReader br = Files.newBufferedReader(file, StandardCharsets.ISO_8859_1)) {
            String h = br.readLine();
            if (h == null || !h.equals(header)) {
                return "header differs";
            }
            for (int i = 0; i < sorted.length; i++) {
                String line = br.readLine();
                if (line == null) {
                    return "file has fewer records than expected (stops at " + i + ")";
                }
                if (!line.equals(sorted[i].line)) {
                    return "line " + (i + 2) + " differs";
                }
            }
            if (br.readLine() != null) {
                return "file has more records than expected";
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ running sorts

    /**
     * Runs one algorithm 'runs' times, each time on a FRESH COPY of the master array.
     * Writes the sorted file (from the last run) and appends every run to the results CSV.
     * Returns the average time in nanoseconds, or -1 if verification failed.
     */
    public static long runAlgorithm(Algo algo, DatasetRecord[] master, String header, String column,
                                    int runs, Path outputDir, Path resultsFile) throws IOException {
        int n = master.length;
        System.out.println();
        System.out.println(">>> " + algo.name + "  (" + algo.complexity + ")  on " + String.format("%,d", n)
                + " records, sorting by '" + column + "', " + runs + " run(s)");
        long total = 0;
        long min = Long.MAX_VALUE;
        long max = 0;
        DatasetRecord[] last = null;
        for (int r = 1; r <= runs; r++) {
            DatasetRecord[] copy = Arrays.copyOf(master, n);   // fresh copy (not timed)
            Thread heartbeat = startHeartbeat(algo.name + " run " + r + "/" + runs);
            long t0 = System.nanoTime();
            algo.sorter.sort(copy);
            long t1 = System.nanoTime();
            stopHeartbeat(heartbeat);
            long ns = t1 - t0;

            String problem = verifySorted(copy, master);       // not timed
            boolean ok = problem == null;
            System.out.println("  Run " + r + ": " + formatTime(ns) + (ok ? "  [verified sorted]" : "  [VERIFICATION FAILED: " + problem + "]"));
            CSVWriter.appendLine(resultsFile, SORT_HEADER, String.join(",",
                    now(), algo.name, column, String.valueOf(n), String.valueOf(r), String.valueOf(ns),
                    String.format("%.3f", ns / 1e6), String.format("%.6f", ns / 1e9), String.valueOf(ok)));
            if (!ok) {
                return -1;
            }
            total += ns;
            min = Math.min(min, ns);
            max = Math.max(max, ns);
            last = copy;
        }
        long avg = total / runs;
        if (runs > 1) {
            System.out.println("  Average: " + formatTime(avg));
            System.out.println("  Fastest: " + formatTime(min) + " | Slowest: " + formatTime(max));
        }
        // write output file (not part of the timing)
        Path out = outputDir.resolve(algo.fileName);
        long w0 = System.nanoTime();
        CSVWriter.writeRecords(out, header, last);
        long w1 = System.nanoTime();
        String fileProblem = verifyFile(out, header, last);
        System.out.println("  Sorted file written: " + out + "  (writing took " + String.format("%.2f", (w1 - w0) / 1e9)
                + " s, NOT included in the sorting time)");
        System.out.println("  File check: " + (fileProblem == null
                ? "OK (header + " + String.format("%,d", n) + " records re-read and compared)" : "FAILED - " + fileProblem));
        System.out.println("  Original data still unchanged in memory: " + masterUnchanged(master));
        return fileProblem == null ? avg : -1;
    }

    /** Same as runAlgorithm with 1 run (used by the self-tests). Returns -1 if verification fails. */
    public static long runAlgorithmQuiet(Algo algo, DatasetRecord[] master, String header, String column,
                                         Path outputDir, Path resultsFile) throws IOException {
        java.io.PrintStream old = System.out;
        System.setOut(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
        try {
            return runAlgorithm(algo, master, header, column, 1, outputDir, resultsFile);
        } finally {
            System.setOut(old);
        }
    }

    private static Thread startHeartbeat(String label) {
        long start = System.nanoTime();
        Thread t = new Thread(() -> {
            try {
                while (true) {
                    Thread.sleep(10_000);
                    System.out.println("  ... " + label + " still running (" + (System.nanoTime() - start) / 1_000_000_000L + " s elapsed)");
                }
            } catch (InterruptedException e) {
                // finished
            }
        });
        t.setDaemon(true);
        t.start();
        return t;
    }

    private static void stopHeartbeat(Thread t) {
        t.interrupt();
    }

    // ------------------------------------------------------------------ comparison

    /** Reads sorting_results.csv and prints the average time per algorithm. */
    public static String comparisonReport(Path sortingResults, Path searchingResults) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("PERFORMANCE COMPARISON (measured values read from the results files)\n");
        sb.append("======================================================================\n");
        if (!Files.exists(sortingResults)) {
            sb.append("No sorting results yet. Run options 2-8 first.\n");
        } else {
            // group key: column | records  ->  algorithm -> list of times
            Map<String, Map<String, List<Long>>> groups = new LinkedHashMap<>();
            try (BufferedReader br = Files.newBufferedReader(sortingResults, StandardCharsets.ISO_8859_1)) {
                br.readLine();
                String line;
                while ((line = br.readLine()) != null) {
                    String[] f = line.split(",");
                    if (f.length < 9 || !f[8].equals("true")) {
                        continue;
                    }
                    String key = f[2] + " | " + String.format("%,d", Long.parseLong(f[3])) + " records";
                    groups.computeIfAbsent(key, k -> new LinkedHashMap<>())
                            .computeIfAbsent(f[1], k -> new ArrayList<>()).add(Long.parseLong(f[5]));
                }
            }
            if (groups.isEmpty()) {
                sb.append("No verified sorting results yet.\n");
            }
            for (Map.Entry<String, Map<String, List<Long>>> g : groups.entrySet()) {
                sb.append("\nSorting column | dataset size: ").append(g.getKey()).append('\n');
                sb.append(String.format("%-16s %5s %16s %16s %16s %10s%n", "Algorithm", "Runs", "Average (ms)", "Min (ms)", "Max (ms)", "x fastest"));
                sb.append("-".repeat(86)).append('\n');
                List<Map.Entry<String, List<Long>>> rows = new ArrayList<>(g.getValue().entrySet());
                rows.sort((a, b) -> Double.compare(avg(a.getValue()), avg(b.getValue()))); // only for display of results table
                double fastest = avg(rows.get(0).getValue());
                for (Map.Entry<String, List<Long>> e : rows) {
                    List<Long> v = e.getValue();
                    long mn = Long.MAX_VALUE;
                    long mx = 0;
                    for (long x : v) { mn = Math.min(mn, x); mx = Math.max(mx, x); }
                    sb.append(String.format("%-16s %5d %,16.3f %,16.3f %,16.3f %10.1f%n", e.getKey(), v.size(),
                            avg(v) / 1e6, mn / 1e6, mx / 1e6, avg(v) / fastest));
                }
                sb.append("Fastest: ").append(rows.get(0).getKey()).append("   Slowest: ")
                        .append(rows.get(rows.size() - 1).getKey()).append('\n');
            }
        }
        sb.append("\nSEARCHING RESULTS (last 15 recorded searches)\n");
        sb.append("---------------------------------------------\n");
        if (!Files.exists(searchingResults)) {
            sb.append("No search results yet. Run options 9 and 10.\n");
        } else {
            List<String> all = Files.readAllLines(searchingResults, StandardCharsets.ISO_8859_1);
            sb.append(String.format("%-17s %-10s %-9s %-6s %12s %16s %16s %14s%n", "Method", "Value", "Found", "Occ.", "Comparisons",
                    "File+search(ns)", "Search only(ns)", "Tree build(ns)"));
            for (int i = Math.max(1, all.size() - 15); i < all.size(); i++) {
                String[] f = all.get(i).split(",", -1);
                if (f.length < 14) continue;
                sb.append(String.format("%-17s %-10s %-9s %-6s %12s %16s %16s %14s%n", f[1], f[4], f[5], f[6], f[8], f[9], f[10], f[11]));
            }
        }
        sb.append("\nNote: these are MEASURED times on this computer. Time complexity (e.g. O(n^2)) is the theoretical growth rate.\n");
        return sb.toString();
    }

    private static double avg(List<Long> v) {
        long s = 0;
        for (long x : v) s += x;
        return (double) s / v.size();
    }
}
