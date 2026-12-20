import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Small automatic tests. Run with:  java -cp bin SelfTest   (or menu option 15).
 * NOTE: java.util.Arrays.sort is used here ONLY to compute the expected answer for the
 * tests. The assignment algorithms never use it.
 */
public final class SelfTest {
    private static int passed;
    private static int failed;

    private SelfTest() {}

    public static void main(String[] args) {
        System.exit(runAll() ? 0 : 1);
    }

    private static void check(boolean ok, String name) {
        if (ok) {
            passed++;
        } else {
            failed++;
            System.out.println("  FAIL: " + name);
        }
    }

    private static DatasetRecord[] make(long[] keys) {
        DatasetRecord[] r = new DatasetRecord[keys.length];
        for (int i = 0; i < keys.length; i++) {
            r[i] = new DatasetRecord(keys[i], i, "id" + i + "," + keys[i] + ",text " + i);
        }
        return r;
    }

    private static DatasetRecord[] expected(DatasetRecord[] src) {
        DatasetRecord[] e = Arrays.copyOf(src, src.length);
        Arrays.sort(e, Comparator.<DatasetRecord>comparingLong(x -> x.key).thenComparingInt(x -> x.rowNumber));
        return e;
    }

    public static boolean runAll() {
        passed = 0;
        failed = 0;
        System.out.println("Running self-tests ...");
        testSorts();
        testBinarySearch();
        testBst();
        try {
            testCsvRoundTrip();
        } catch (IOException e) {
            check(false, "CSV round trip threw " + e);
        }
        System.out.println("Self-tests finished: " + passed + " checks passed, " + failed + " failed.");
        return failed == 0;
    }

    private static void testSorts() {
        Random rnd = new Random(42);
        int[] sizes = {0, 1, 2, 3, 15, 16, 17, 100, 1000, 3000};
        for (PerformanceAnalyzer.Algo algo : PerformanceAnalyzer.ALGOS) {
            for (int n : sizes) {
                for (int kind = 0; kind < 6; kind++) {
                    long[] k = new long[n];
                    for (int i = 0; i < n; i++) {
                        switch (kind) {
                            case 0 -> k[i] = rnd.nextInt(1_000_000);        // random
                            case 1 -> k[i] = rnd.nextInt(5);                // many duplicates
                            case 2 -> k[i] = 7;                             // all equal
                            case 3 -> k[i] = i;                             // already sorted
                            case 4 -> k[i] = n - i;                         // reverse sorted
                            default -> k[i] = rnd.nextInt(2001) - 1000;     // negatives
                        }
                    }
                    DatasetRecord[] master = make(k);
                    DatasetRecord[] a = Arrays.copyOf(master, n);
                    algo.sorter.sort(a);
                    DatasetRecord[] e = expected(master);
                    boolean same = a.length == e.length;
                    for (int i = 0; same && i < n; i++) {
                        same = a[i] == e[i];     // same object => whole record kept together
                    }
                    check(same, algo.name + " n=" + n + " kind=" + kind);
                    check(PerformanceAnalyzer.verifySorted(a, master) == null, algo.name + " verify n=" + n + " kind=" + kind);
                    check(PerformanceAnalyzer.masterUnchanged(master), algo.name + " master unchanged");
                }
            }
        }
        System.out.println("  sorting tests done (6 algorithms x 10 sizes x 6 data patterns)");
    }

    private static void testBinarySearch() {
        long[] keys = {1, 3, 3, 3, 5, 8, 8, 13, 21};
        BinarySearch.Result r = BinarySearch.search(keys, 3);
        check(r.found && r.firstIndex == 1 && r.lastIndex == 3 && r.occurrences() == 3, "binary search duplicates");
        r = BinarySearch.search(keys, 1);
        check(r.found && r.firstIndex == 0 && r.occurrences() == 1, "binary search first element");
        r = BinarySearch.search(keys, 21);
        check(r.found && r.firstIndex == 8 && r.occurrences() == 1, "binary search last element");
        check(!BinarySearch.search(keys, 4).found, "binary search missing (middle)");
        check(!BinarySearch.search(keys, 0).found, "binary search missing (below)");
        check(!BinarySearch.search(keys, 100).found, "binary search missing (above)");
        check(!BinarySearch.search(new long[0], 5).found, "binary search empty array");
        Random rnd = new Random(1);
        long[] big = new long[5000];
        for (int i = 0; i < big.length; i++) big[i] = rnd.nextInt(3000);
        Arrays.sort(big);
        boolean ok = true;
        for (long t = -5; t < 3005; t++) {
            int cnt = 0;
            int first = -1;
            for (int i = 0; i < big.length; i++) {
                if (big[i] == t) { cnt++; if (first < 0) first = i; }
            }
            BinarySearch.Result b = BinarySearch.search(big, t);
            if (b.found != (cnt > 0) || b.occurrences() != cnt || (cnt > 0 && b.firstIndex != first)) ok = false;
        }
        check(ok, "binary search vs linear scan on 3010 values");
        System.out.println("  binary search tests done");
    }

    private static void testBst() {
        BinarySearchTree t = new BinarySearchTree();
        check(!t.search(5).found && t.height() == 0, "empty BST");
        long[] keys = {50, 30, 70, 30, 20, 40, 60, 80, 30, 50};
        for (int i = 0; i < keys.length; i++) t.insert(keys[i], i);
        BinarySearchTree.SearchResult r = t.search(30);
        check(r.found && r.occurrences() == 3 && r.rows.contains(1) && r.rows.contains(3) && r.rows.contains(8), "BST duplicates keep all rows");
        check(t.search(50).occurrences() == 2, "BST duplicate root key");
        check(!t.search(55).found && !t.search(-1).found && !t.search(1000).found, "BST missing values");
        check(t.distinctKeys() == 7 && t.totalInserted() == 10, "BST node counts");
        check(t.height() == 3, "BST height of small tree");
        BinarySearchTree degenerate = new BinarySearchTree();
        for (int i = 0; i < 100_000; i++) degenerate.insert(i, i);   // would overflow a recursive version
        check(degenerate.height() == 100_000 && degenerate.search(99_999).found, "degenerate BST (height n) works without stack overflow");
        check(BinarySearchTree.idealHeight(7) == 3 && BinarySearchTree.idealHeight(8) == 4 && BinarySearchTree.idealHeight(0) == 0, "ideal height");
        System.out.println("  BST tests done");
    }

    private static void testCsvRoundTrip() throws IOException {
        Path dir = Files.createTempDirectory("sorttest");
        Path in = dir.resolve("input.csv");
        String content = "Name,Score,Note\r\n"
                + "\"Smith, John\",50,\"has, comma\"\r\n"
                + "Anna,10,plain\r\n"
                + "\"Quote \"\"Q\"\"\",50,dup of 50\r\n"
                + "Bob,-5,negative\r\n"
                + "Cara,99,top\r\n";
        Files.write(in, content.getBytes(StandardCharsets.ISO_8859_1));
        String hashBefore = DatasetAnalyzer.sha256(in);

        CSVReader.RawData raw = CSVReader.readRaw(in, false);
        check(raw.header.equals("Name,Score,Note") && raw.lines.size() == 5, "CSV header and record count");
        check(raw.columnIndex("score") == 1, "column lookup ignores case");
        DatasetRecord[] master = CSVReader.buildRecords(raw, 1);
        check(master[0].key == 50 && master[0].line.startsWith("\"Smith, John\""), "quoted field with comma kept in one record");
        check(CSVReader.splitLine("\"Quote \"\"Q\"\"\",50,x")[0].equals("Quote \"Q\""), "escaped quotes parsed");

        DatasetAnalyzer.Report rep = DatasetAnalyzer.analyze(raw);
        check(rep.rows == 5 && rep.columns == 3 && rep.malformedRows == 0 && rep.duplicateRows == 0, "analyzer counts");
        check(rep.info.get(1).isInteger() && !rep.info.get(0).isInteger(), "analyzer detects integer column");

        List<String> expectedLines = new ArrayList<>();
        for (DatasetRecord r : expected(master)) expectedLines.add(r.line);
        for (PerformanceAnalyzer.Algo algo : PerformanceAnalyzer.ALGOS) {
            Path results = dir.resolve("res.csv");
            long avg = PerformanceAnalyzer.runAlgorithmQuiet(algo, master, raw.header, "Score", dir, results);
            check(avg >= 0, algo.name + " end-to-end run verified");
            List<String> out = Files.readAllLines(dir.resolve(algo.fileName), StandardCharsets.ISO_8859_1);
            check(out.get(0).equals("Name,Score,Note") && out.size() == 6 && out.subList(1, 6).equals(expectedLines),
                    algo.name + " output file has header and correct order");
            // binary search on the written file
            CSVReader.Loaded l = CSVReader.readRecords(dir.resolve(algo.fileName), "Score");
            long[] k = new long[l.records.length];
            for (int i = 0; i < k.length; i++) k[i] = l.records[i].key;
            BinarySearch.Result b = BinarySearch.search(k, 50);
            check(b.found && b.occurrences() == 2 && !BinarySearch.search(k, 51).found, algo.name + " file + binary search");
        }
        check(PerformanceAnalyzer.masterUnchanged(master), "master array unchanged after all runs");
        check(DatasetAnalyzer.sha256(in).equals(hashBefore), "original input file unchanged (SHA-256)");
        System.out.println("  CSV / file tests done");
    }
}
