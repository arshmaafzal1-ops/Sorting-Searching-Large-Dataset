import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Console menu for the project "Sorting and Searching on a Large Dataset".
 * Start it from the PROJECT ROOT folder (the folder that contains dataset/, src/, output/).
 */
public class Main {
    private static final long SLOW_LIMIT = 20_000;   // above this, O(n^2) sorts get a warning

    private final BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
    private Path root;
    private Path datasetPath;
    private Path outputDir;
    private Path resultsDir;
    private Path sortingResults;
    private Path searchingResults;

    private CSVReader.RawData raw;
    private DatasetAnalyzer.Report report;
    private DatasetAnalyzer.ColumnInfo column;
    private DatasetRecord[] master;     // ALL records, never sorted or modified
    private DatasetRecord[] work;       // the first 'limit' records (all of them by default)
    private String datasetSha;
    private boolean eof = false;

    public static void main(String[] args) throws Exception {
        new Main().start(args);
    }

    // ------------------------------------------------------------------ start-up

    private void start(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("--selftest")) {
            System.exit(SelfTest.runAll() ? 0 : 1);
        }
        root = findRoot();
        datasetPath = args.length > 0 ? Paths.get(args[0]).toAbsolutePath() : root.resolve("dataset").resolve("original_dataset.csv");
        outputDir = root.resolve("output");
        resultsDir = root.resolve("results");
        sortingResults = resultsDir.resolve("sorting_results.csv");
        searchingResults = resultsDir.resolve("searching_results.csv");

        System.out.println("========================================");
        System.out.println("SORTING AND SEARCHING ON A LARGE DATASET");
        System.out.println("========================================");
        if (!Files.exists(datasetPath)) {
            System.out.println("ERROR: dataset not found: " + datasetPath);
            System.out.println("Put your CSV file at dataset/original_dataset.csv (or pass its path as an argument).");
            return;
        }
        loadDataset();
        if (eof) return;
        menuLoop();
        // final integrity check of the original file
        try {
            String after = DatasetAnalyzer.sha256(datasetPath);
            System.out.println("Original dataset file unchanged: " + after.equals(datasetSha));
        } catch (IOException e) {
            System.out.println("Could not re-check the dataset file: " + e.getMessage());
        }
        System.out.println("Goodbye!");
    }

    private Path findRoot() {
        Path cwd = Paths.get("").toAbsolutePath();
        if (Files.isDirectory(cwd.resolve("dataset"))) return cwd;
        Path parent = cwd.getParent();
        if (parent != null && Files.isDirectory(parent.resolve("dataset"))) return parent;
        return cwd;
    }

    private void loadDataset() throws IOException {
        System.out.println("Dataset file: " + datasetPath);
        System.out.println("Reading the file (this can take several seconds for large files)...");
        long t0 = System.nanoTime();
        raw = CSVReader.readRaw(datasetPath, true);
        System.out.printf("Read %,d records, %d columns in %.2f s%n", raw.lines.size(), raw.columns.length, (System.nanoTime() - t0) / 1e9);
        System.out.println("Analysing columns (types, missing values, duplicates)...");
        t0 = System.nanoTime();
        report = DatasetAnalyzer.analyze(raw);
        datasetSha = DatasetAnalyzer.sha256(datasetPath);
        System.out.printf("Analysis finished in %.2f s%n", (System.nanoTime() - t0) / 1e9);
        if (report.rows <= 100_000) {
            System.out.println("WARNING: this dataset has only " + report.rows + " rows. The assignment requires MORE than 100,000.");
        }
        chooseColumn();
        if (eof) return;
        System.out.println("Preparing records...");
    }

    private void chooseColumn() throws IOException {
        List<DatasetAnalyzer.ColumnInfo> usable = new ArrayList<>();
        System.out.println();
        System.out.println("Integer columns without missing values (can be used for sorting/searching):");
        for (DatasetAnalyzer.ColumnInfo ci : report.info) {
            if (ci.isInteger() && ci.missing == 0) {
                usable.add(ci);
                String note = ci.sortedAscending ? "  <- already sorted, not a good choice" : "";
                System.out.printf("  - %-20s min=%,d max=%,d distinct=%,d%s%n", ci.name, ci.min, ci.max, ci.distinctCount, note);
            }
        }
        if (usable.isEmpty()) {
            System.out.println("ERROR: no usable integer column found. The assignment needs at least one.");
            eof = true;
            return;
        }
        DatasetAnalyzer.ColumnInfo def = report.recommended != null ? report.recommended : usable.get(0);
        while (true) {
            String ans = ask("Enter the column name to sort/search by [Enter = " + def.name + "]: ");
            if (ans == null) { eof = true; return; }
            ans = ans.trim();
            DatasetAnalyzer.ColumnInfo pick = null;
            if (ans.isEmpty()) {
                pick = def;
            } else {
                for (DatasetAnalyzer.ColumnInfo ci : usable) {
                    if (ci.name.equalsIgnoreCase(ans)) pick = ci;
                }
            }
            if (pick != null) {
                column = pick;
                break;
            }
            System.out.println("That is not one of the columns listed above. Try again.");
        }
        master = CSVReader.buildRecords(raw, column.index);
        work = master;
        System.out.println("Selected column: " + column.name + "   Records: " + String.format("%,d", work.length));
        saveSummary();
    }

    private void saveSummary() throws IOException {
        String text = DatasetAnalyzer.format(report, datasetPath, datasetSha, column, work.length);
        CSVWriter.writeText(resultsDir.resolve("dataset_summary.txt"), text);
    }

    // ------------------------------------------------------------------ menu

    private void menuLoop() throws IOException {
        while (true) {
            System.out.println();
            System.out.println("========================================");
            System.out.println("SORTING AND SEARCHING ON A LARGE DATASET");
            System.out.println("========================================");
            System.out.printf("[Column: %s | Records in use: %,d of %,d]%n", column.name, work.length, master.length);
            System.out.println("1. Display Dataset Information");
            System.out.println("2. Run Bubble Sort");
            System.out.println("3. Run Selection Sort");
            System.out.println("4. Run Insertion Sort");
            System.out.println("5. Run Merge Sort");
            System.out.println("6. Run Quick Sort");
            System.out.println("7. Run Heap Sort");
            System.out.println("8. Run All Sorting Algorithms");
            System.out.println("9. Binary Search");
            System.out.println("10. Build BST and Search");
            System.out.println("11. Display Performance Comparison");
            System.out.println("12. Exit");
            System.out.println("-- extra options --");
            System.out.println("13. Set number of records to use (for quick tests of slow algorithms)");
            System.out.println("14. Change the sort/search column");
            System.out.println("15. Run self-tests (small automatic tests)");
            String s = ask("Enter your choice: ");
            if (s == null) return;
            int choice;
            try {
                choice = Integer.parseInt(s.trim());
            } catch (NumberFormatException e) {
                System.out.println("Please enter a number from 1 to 15.");
                continue;
            }
            try {
                switch (choice) {
                    case 1 -> showInfo();
                    case 2, 3, 4, 5, 6, 7 -> runSingle(ALGO(choice - 2));
                    case 8 -> runAll();
                    case 9 -> binarySearchMenu();
                    case 10 -> bstMenu();
                    case 11 -> System.out.println("\n" + PerformanceAnalyzer.comparisonReport(sortingResults, searchingResults));
                    case 12 -> { return; }
                    case 13 -> setLimit();
                    case 14 -> changeColumn();
                    case 15 -> SelfTest.runAll();
                    default -> System.out.println("Please enter a number from 1 to 15.");
                }
            } catch (IOException | RuntimeException e) {
                System.out.println("ERROR: " + e.getMessage());
            }
            if (eof) return;
        }
    }

    private static PerformanceAnalyzer.Algo ALGO(int i) {
        return PerformanceAnalyzer.ALGOS[i];
    }

    private void showInfo() throws IOException {
        saveSummary();
        System.out.println();
        System.out.println(DatasetAnalyzer.format(report, datasetPath, datasetSha, column, work.length));
        System.out.println("(saved to " + resultsDir.resolve("dataset_summary.txt") + ")");
        System.out.println("First 3 records of the selected column '" + column.name + "':");
        for (int i = 0; i < Math.min(3, work.length); i++) {
            System.out.println("  row " + (i + 1) + ": key=" + work[i].key + " | " + work[i].line);
        }
    }

    private void setLimit() throws IOException {
        System.out.printf("Currently using %,d of %,d records.%n", work.length, master.length);
        System.out.println("Using fewer records is only for quick tests. Results are always labelled with the number of records used.");
        String s = ask("Number of records to use (Enter = all " + master.length + "): ");
        if (s == null) return;
        s = s.trim().replace(",", "");
        if (s.isEmpty()) {
            work = master;
        } else {
            int n;
            try {
                n = Integer.parseInt(s);
            } catch (NumberFormatException e) {
                System.out.println("Not a valid number.");
                return;
            }
            if (n < 1 || n > master.length) {
                System.out.println("Enter a number between 1 and " + master.length);
                return;
            }
            work = Arrays.copyOf(master, n);   // the first n records, original order
        }
        System.out.printf("Now using %,d records.%n", work.length);
        saveSummary();
    }

    private void changeColumn() throws IOException {
        chooseColumn();
    }

    // ------------------------------------------------------------------ sorting

    private int askRuns(boolean slow) throws IOException {
        String s = ask("How many repeated runs for averaging? [Enter = 1" + (slow ? "" : ", 3-5 recommended for fast algorithms") + "]: ");
        if (s == null || s.trim().isEmpty()) return 1;
        try {
            int r = Integer.parseInt(s.trim());
            return Math.max(1, Math.min(r, 50));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    private boolean confirmSlow(PerformanceAnalyzer.Algo a) throws IOException {
        if (!a.slow || work.length <= SLOW_LIMIT) return true;
        System.out.printf("%nWARNING: %s is O(n^2). With %,d records it may take MANY MINUTES or even HOURS.%n", a.name, work.length);
        System.out.println("The program will print a message every 10 seconds while it works, and you cannot stop it except with Ctrl+C.");
        System.out.println("Tip: use option 13 to test with e.g. 10,000 or 50,000 records first.");
        String s = ask("Do you really want to run " + a.name + " on " + String.format("%,d", work.length) + " records? (y/N): ");
        return s != null && s.trim().equalsIgnoreCase("y");
    }

    private void runSingle(PerformanceAnalyzer.Algo a) throws IOException {
        if (!confirmSlow(a)) {
            System.out.println("Skipped " + a.name + ".");
            return;
        }
        int runs = askRuns(a.slow);
        PerformanceAnalyzer.runAlgorithm(a, work, raw.header, column.name, runs, outputDir, sortingResults);
    }

    private void runAll() throws IOException {
        System.out.println("This runs all six algorithms, one after another, each on a fresh copy of the same data.");
        boolean includeSlow = true;
        if (work.length > SLOW_LIMIT) {
            System.out.printf("WARNING: Bubble, Selection and Insertion sort are O(n^2). On %,d records they can take minutes to hours EACH.%n", work.length);
            String s = ask("Include the three slow algorithms? (y/N): ");
            includeSlow = s != null && s.trim().equalsIgnoreCase("y");
        }
        int runs = askRuns(false);
        for (PerformanceAnalyzer.Algo a : PerformanceAnalyzer.ALGOS) {
            if (a.slow && !includeSlow) {
                System.out.println("\nSkipped " + a.name + " (not confirmed).");
                continue;
            }
            PerformanceAnalyzer.runAlgorithm(a, work, raw.header, column.name, runs, outputDir, sortingResults);
        }
        System.out.println("\nAll requested algorithms finished. Use option 11 to see the comparison.");
    }

    // ------------------------------------------------------------------ binary search

    private void binarySearchMenu() throws IOException {
        List<Path> files = new ArrayList<>();
        for (PerformanceAnalyzer.Algo a : PerformanceAnalyzer.ALGOS) {
            Path p = outputDir.resolve(a.fileName);
            if (Files.exists(p)) files.add(p);
        }
        if (files.isEmpty()) {
            System.out.println("No sorted file found in " + outputDir);
            System.out.println("Run at least one sorting algorithm first (for example option 5 - Merge Sort).");
            return;
        }
        Path file = files.get(0);
        if (files.size() > 1) {
            System.out.println("Sorted files available:");
            for (int i = 0; i < files.size(); i++) {
                System.out.println("  " + (i + 1) + ". " + files.get(i).getFileName());
            }
            String s = ask("Which file? [Enter = 1]: ");
            if (s == null) return;
            try {
                int k = s.trim().isEmpty() ? 1 : Integer.parseInt(s.trim());
                if (k >= 1 && k <= files.size()) file = files.get(k - 1);
            } catch (NumberFormatException e) { /* keep default */ }
        }
        System.out.println("Reading " + file.getFileName() + " ...");
        long r0 = System.nanoTime();
        CSVReader.Loaded loaded = CSVReader.readRecords(file, column.name);
        long[] keys = new long[loaded.records.length];
        for (int i = 0; i < keys.length; i++) keys[i] = loaded.records[i].key;
        long readNs = System.nanoTime() - r0;
        System.out.printf("Loaded %,d records. File reading + parsing time: %s%n", keys.length, PerformanceAnalyzer.formatTime(readNs));
        if (!BinarySearch.isSorted(keys)) {
            System.out.println("WARNING: this file is NOT sorted by '" + column.name + "' - binary search results would be wrong.");
            return;
        }
        System.out.printf("Range of '%s' in this file: %,d to %,d%n", column.name, keys[0], keys[keys.length - 1]);
        while (true) {
            String s = ask("\nEnter a value to search (blank = back to menu): ");
            if (s == null || s.trim().isEmpty()) return;
            long target;
            try {
                target = Long.parseLong(s.trim().replace(",", ""));
            } catch (NumberFormatException e) {
                System.out.println("Please enter a whole number.");
                continue;
            }
            long s0 = System.nanoTime();
            BinarySearch.Result res = BinarySearch.search(keys, target);
            long searchNs = System.nanoTime() - s0;
            long rep0 = System.nanoTime();
            for (int i = 0; i < 1000; i++) BinarySearch.search(keys, target);
            long avgNs = (System.nanoTime() - rep0) / 1000;

            if (res.found) {
                System.out.printf("FOUND %,d: %,d record(s). First at sorted position %,d (index %,d, file line %,d), last at position %,d.%n",
                        target, res.occurrences(), res.firstIndex + 1, res.firstIndex, res.firstIndex + 2, res.lastIndex + 1);
                int show = Math.min(3, res.occurrences());
                for (int i = 0; i < show; i++) {
                    System.out.println("   position " + (res.firstIndex + i + 1) + ": " + loaded.records[res.firstIndex + i].line);
                }
                if (res.occurrences() > show) System.out.println("   ... and " + (res.occurrences() - show) + " more record(s) with the same value");
            } else {
                System.out.printf("NOT FOUND: %,d does not exist in column '%s'.%n", target, column.name);
            }
            System.out.println("Comparisons made           : " + res.comparisons);
            System.out.println("Searching only (1 search)  : " + PerformanceAnalyzer.formatTime(searchNs));
            System.out.println("Searching only (avg of 1000): " + PerformanceAnalyzer.formatTime(avgNs));
            System.out.println("File reading + searching   : " + PerformanceAnalyzer.formatTime(readNs + searchNs));
            CSVWriter.appendLine(searchingResults, PerformanceAnalyzer.SEARCH_HEADER, String.join(",",
                    PerformanceAnalyzer.now(), "Binary Search", column.name, String.valueOf(keys.length), String.valueOf(target),
                    String.valueOf(res.found), String.valueOf(res.occurrences()), res.found ? String.valueOf(res.firstIndex + 1) : "-",
                    String.valueOf(res.comparisons), String.valueOf(readNs + searchNs), String.valueOf(searchNs), "-", "-",
                    file.getFileName().toString()));
        }
    }

    // ------------------------------------------------------------------ BST

    private void bstMenu() throws IOException {
        System.out.println("Build the BST from:");
        System.out.println("  1. the records in ORIGINAL file order (normal case)");
        System.out.println("  2. the records in already SORTED order (demonstrates an UNBALANCED tree)");
        String s = ask("Choice [Enter = 1]: ");
        if (s == null) return;
        boolean sortedOrder = s.trim().equals("2");
        DatasetRecord[] source;
        String sourceName;
        if (sortedOrder) {
            int limit = Math.min(work.length, 10_000);
            String l = ask(String.format("Inserting sorted keys makes the tree a linked list (O(n^2) build). How many records? [Enter = %,d]: ", limit));
            if (l == null) return;
            try {
                if (!l.trim().isEmpty()) limit = Math.max(1, Math.min(work.length, Integer.parseInt(l.trim().replace(",", ""))));
            } catch (NumberFormatException e) { /* keep default */ }
            DatasetRecord[] copy = Arrays.copyOf(work, work.length);
            MergeSort.sort(copy);                       // order preparation, not timed
            source = Arrays.copyOf(copy, limit);
            sourceName = "sorted order (first " + limit + " sorted records)";
        } else {
            source = work;
            sourceName = "original order";
        }
        System.out.printf("Building the BST from %,d records in %s ...%n", source.length, sourceName);
        BinarySearchTree tree = new BinarySearchTree();
        long b0 = System.nanoTime();
        for (DatasetRecord r : source) tree.insert(r.key, r.rowNumber);
        long buildNs = System.nanoTime() - b0;
        int height = tree.height();
        int ideal = BinarySearchTree.idealHeight(tree.distinctKeys());
        System.out.println("Tree construction time : " + PerformanceAnalyzer.formatTime(buildNs));
        System.out.printf("Records inserted       : %,d (distinct keys / nodes: %,d, duplicates stored inside existing nodes: %,d)%n",
                tree.totalInserted(), tree.distinctKeys(), tree.totalInserted() - tree.distinctKeys());
        System.out.printf("Tree height            : %,d   (a perfectly balanced tree with this many nodes would have height %d)%n", height, ideal);
        if (height > 4L * ideal) {
            System.out.println("The tree is UNBALANCED: a search may need up to " + String.format("%,d", height)
                    + " comparisons instead of about " + ideal + ". In the worst case (sorted input) the BST becomes a linked list and search is O(n).");
        } else {
            System.out.println("The tree is reasonably balanced (random insertion order gives height about 2*ln(n)), so search is about O(log n).");
        }
        while (true) {
            String v = ask("\nEnter a value to search (blank = back to menu): ");
            if (v == null || v.trim().isEmpty()) return;
            long target;
            try {
                target = Long.parseLong(v.trim().replace(",", ""));
            } catch (NumberFormatException e) {
                System.out.println("Please enter a whole number.");
                continue;
            }
            long s0 = System.nanoTime();
            BinarySearchTree.SearchResult res = tree.search(target);
            long searchNs = System.nanoTime() - s0;
            long rep0 = System.nanoTime();
            for (int i = 0; i < 1000; i++) tree.search(target);
            long avgNs = (System.nanoTime() - rep0) / 1000;
            if (res.found) {
                System.out.printf("FOUND %,d: %,d record(s) with this value in the tree.%n", target, res.occurrences());
                int show = Math.min(3, res.occurrences());
                for (int i = 0; i < show; i++) {
                    int row = res.rows.get(i);
                    System.out.println("   original row " + (row + 1) + ": " + master[row].line);
                }
                if (res.occurrences() > show) System.out.println("   ... and " + (res.occurrences() - show) + " more");
            } else {
                System.out.printf("NOT FOUND: %,d is not in the tree.%n", target);
            }
            System.out.println("Comparisons made           : " + res.comparisons);
            System.out.println("Tree construction time     : " + PerformanceAnalyzer.formatTime(buildNs) + " (separate from search time)");
            System.out.println("Searching only (1 search)  : " + PerformanceAnalyzer.formatTime(searchNs));
            System.out.println("Searching only (avg of 1000): " + PerformanceAnalyzer.formatTime(avgNs));
            CSVWriter.appendLine(searchingResults, PerformanceAnalyzer.SEARCH_HEADER, String.join(",",
                    PerformanceAnalyzer.now(), "BST Search", column.name, String.valueOf(tree.totalInserted()), String.valueOf(target),
                    String.valueOf(res.found), String.valueOf(res.occurrences()), "-", String.valueOf(res.comparisons),
                    "-", String.valueOf(searchNs), String.valueOf(buildNs), String.valueOf(height),
                    sortedOrder ? "BST built from sorted order" : "BST built from original order"));
        }
    }

    // ------------------------------------------------------------------ helpers

    private String ask(String prompt) throws IOException {
        System.out.print(prompt);
        System.out.flush();
        String line = in.readLine();
        if (line == null) {
            eof = true;
            System.out.println();
        }
        return line;
    }
}
