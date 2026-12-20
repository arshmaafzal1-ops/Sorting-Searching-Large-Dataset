# Sorting and Searching on a Large Dataset (Java 21)

A console project for the *Data Structures* course. It reads a CSV file with almost **one million** movie
records, sorts it with **six algorithms written by hand**, writes six sorted files, measures execution time with
`System.nanoTime()`, and searches with **Binary Search** and a hand-written **Binary Search Tree**.

## 1. Objectives
1. Use a real dataset with more than 100,000 rows.
2. Implement Bubble, Selection, Insertion, Merge, Quick and Heap Sort manually (no `Arrays.sort`, `Collections.sort`, `List.sort`).
3. Sort *whole records* by an integer column without breaking the link between columns.
4. Measure and compare the running times honestly.
5. Implement Binary Search (timing with and without file reading) and a BST (build time vs search time).

## 2. Dataset information (verified by the program)
| | |
|---|---|
| File | `dataset/original_dataset.csv` (your `movies_dataset.csv`, copied unchanged) |
| Size | 151,335,822 bytes (144 MB) |
| Data rows | **999,999** (+1 header line) → satisfies "more than 100,000" |
| Columns | 17: MovieID, Title, Genre, ReleaseYear, ReleaseDate, Country, BudgetUSD, US_BoxOfficeUSD, Global_BoxOfficeUSD, Opening_Day_SalesUSD, One_Week_SalesUSD, IMDbRating, RottenTomatoesScore, NumVotesIMDb, NumVotesRT, Director, LeadActor |
| Integer columns | MovieID, ReleaseYear, RottenTomatoesScore, NumVotesIMDb, NumVotesRT |
| Missing values / duplicate rows | 0 / 0 |
| Default sort column | **NumVotesIMDb** (70,288 distinct values, so many duplicates; not pre-sorted) |

Notes / limitations
* `MovieID` is already in ascending order and unique, so it is a poor column to demonstrate sorting.
* Budget, box-office and rating columns are decimals, not integers (the assignment asks for an integer column).
* The file uses Windows line endings (CRLF). Sorted output files use `\n`, so they are 1 byte per line smaller; the data is identical.
* I could not find the dataset's name/author inside the file. Write the Kaggle name and URL in your report yourself.

## 3. Technologies
Java 21, only the standard library (`java.io`, `java.nio.file`, `java.util`). No Maven/Gradle, no external jars.
`java.util.Arrays.copyOf` is used only to copy arrays; `Arrays.sort` is used **only inside `SelfTest`** to compute the expected answer of tests.
(`PerformanceAnalyzer` also sorts a handful of table rows for display with `List.sort`; that is not the assignment sorting.)

## 4. Folder structure
```
SortingSearchingProject/
├── dataset/original_dataset.csv     the original data (never modified)
├── src/                             all Java source files
├── bin/                             compiled .class files (created when you compile)
├── output/                          the six sorted CSV files (created when you run the sorts)
├── results/                         sorting_results.csv, searching_results.csv, dataset_summary.txt
├── report/REPORT_TEMPLATE.md        report template with placeholders
├── .vscode/                         VS Code settings and launch configurations
├── run.sh / run.bat                 compile + run helper scripts
├── README.md  and  .gitignore
```
Sorted files are about 150 MB each, so they are **not** included in the ZIP; the program creates them.

## 5. How to run

### 5.1 Requirements
* **JDK 21 (a full JDK, not only a JRE)** – check with `java -version` and `javac -version` (both should say 21).
  Download "Temurin 21" from adoptium.net if needed.
* VS Code with the **Extension Pack for Java** (Microsoft).
* About **2 GB of free RAM** for the full dataset (the scripts use `-Xmx2g`).

### 5.2 In VS Code
1. Extract the ZIP. In VS Code choose **File → Open Folder…** and select `SortingSearchingProject`.
2. Open the Terminal (**Terminal → New Terminal**); it must be inside the project root.
3. Compile and run:
   * Windows: `run.bat`   |   Linux/macOS: `./run.sh`
   * or manually:
     ```
     javac -d bin src/*.java          (Windows: javac -d bin src\*.java)
     java -Xmx2g -cp bin Main
     ```
4. Alternative: open `src/Main.java` and press **Run ▶** or F5 (the launch configuration sets the working directory and memory).
   Always run from the project root, otherwise `dataset/original_dataset.csv` will not be found (the program also checks the parent folder if started from `src/`).
5. Self-tests only: `java -cp bin SelfTest` (or menu option 15, or `java -cp bin Main --selftest`).

You can pass another CSV file: `java -Xmx2g -cp bin Main path/to/file.csv`.

### 5.3 Selecting the numeric column
At start-up the program lists all integer columns with no missing values and suggests the best one. Type a column
name (e.g. `NumVotesRT`) or press **Enter** to accept the recommendation. Menu option 14 changes it later.
Results are labelled with the column name and record count.

### 5.4 Menu
| Option | What it does |
|---|---|
| 1 | Shows and saves the dataset summary (rows, columns, types, missing, duplicates, SHA-256) |
| 2–7 | Runs one sorting algorithm (asks for number of repeated runs, warns if it is O(n²) on big data) |
| 8 | Runs all six (asks whether to include the three slow ones) |
| 9 | Binary Search on a sorted file from `output/` (asks which file, then values to search) |
| 10 | Builds a BST and searches (from original order, or sorted order to show an unbalanced tree) |
| 11 | Shows the comparison table of all recorded measurements (averages, min, max) |
| 12 | Exit (also re-checks that the original dataset file is unchanged) |
| 13 | *Extra:* use only the first N records (for quick tests of slow algorithms) |
| 14 | *Extra:* change the numeric column |
| 15 | *Extra:* run the self-tests |

Typical order: **5 → 6 → 7** (fast sorts, try 3–5 runs) → **9** → **10** → **11**. Then try **13** with 10,000 / 50,000 / 100,000 records and run option 8 to see the slow ones.
The program never silently shrinks the data: the menu header always shows "Records in use: X of Y", and every row in the results CSV stores the record count.

### 5.5 Output files
* `output/bubble_sorted.csv`, `selection_sorted.csv`, `insertion_sorted.csv`, `merge_sorted.csv`, `quick_sorted.csv`, `heap_sorted.csv`
  – header + all records, ascending by the selected column. Because duplicates are ordered by original row number, all six files are byte-identical when sorted from the same data.
* `results/sorting_results.csv` – one row per run (timestamp, algorithm, column, records, run, time_ns, time_ms, time_seconds, verified). New runs are appended.
* `results/searching_results.csv` – one row per search.
* `results/dataset_summary.txt` – dataset facts.

## 6. How execution time is measured
* `System.nanoTime()` is called immediately before and after `sorter.sort(copy)`; the difference is the time.
* **Not included:** reading the CSV, copying the master array (every run gets a *fresh copy of the same original data*), verification, writing the sorted file.
* **Binary Search:** (a) *file reading + searching* = reading/parsing the sorted file + building the key array + one search; (b) *searching only*. Because one search takes microseconds, the program also shows the average of 1000 repeated searches. The first single search can look slow because of JVM warm-up.
* **BST:** construction time (all inserts) and search time are reported separately.
* The JVM compiles code while running (JIT), so the first run of an algorithm can be slower than later ones; use 3–5 runs for the fast algorithms. Timings depend on your CPU, RAM and what else is running. No numbers are invented: option 11 only reports what was measured and saved.
* Measured time ≠ complexity. Complexity (e.g. O(n²)) is the *theoretical growth rate*; the measured times show how that behaves on your machine.

### Example measurements from the developer's test run
Test environment: 1 CPU core, Java 21, `-Xmx2g`. **Your numbers will differ** – measure your own for the report.

| Algorithm | 10,000 recs | 50,000 recs | 100,000 recs | 999,999 recs |
|---|---|---|---|---|
| Bubble | 258 ms | 6,573 ms | 30,516 ms | not run (see below) |
| Selection | 61 ms | 1,510 ms | 10,115 ms | not run |
| Insertion | 31 ms | 853 ms | 5,240 ms | not run |
| Merge | 4.8 ms | 6.8 ms | 11.2 ms | 186.6 ms (avg of 3 runs) |
| Quick | 5.1 ms | 15.0 ms | 10.1 ms | 251.5 ms (avg of 3 runs) |
| Heap | 3.8 ms | 19.4 ms | 27.4 ms | 934.6 ms (avg of 3 runs) |

(10k–100k: single runs, so noisy; the small sizes are affected by JIT warm-up.)
**The three O(n²) sorts were not run on all 999,999 records in testing.** Going from 50,000 to 100,000 records multiplied their time by about 4–6, as O(n²) predicts. A rough *extrapolation* (an estimate, not a measurement) for 1,000,000 records is 100× the 100,000 time: Bubble ≈ 50 minutes, Selection ≈ 17 minutes, Insertion ≈ 9 minutes on that machine. You can run them (option 2/3/4 asks for confirmation) – just be patient; a progress line appears every 10 seconds.

## 7. How every algorithm works (viva notes)
All sorts compare `DatasetRecord.less(a, b)`: smaller key first; equal keys → smaller original row number first.

* **Bubble Sort** – repeatedly swap neighbouring elements that are out of order; the biggest element "bubbles" to the end each pass. We remember the last swap position so later passes get shorter, and we stop when no swap happens.
* **Selection Sort** – for position i, find the minimum of the rest and swap it into i. Always ~n²/2 comparisons, but at most n−1 swaps.
* **Insertion Sort** – grow a sorted left part; take the next element and shift bigger ones right to make room. Very fast on nearly-sorted data; also used by Quick Sort for tiny ranges.
* **Merge Sort** – split in half, sort each half recursively, merge the two sorted halves with a helper array. Always O(n log n); needs O(n) extra memory; stable.
* **Quick Sort** – pick a pivot (median of first/middle/last), partition into smaller-left and larger-right, recurse on both sides. Recursing into the smaller side first keeps the stack depth O(log n). Parts smaller than 16 use insertion sort.
* **Heap Sort** – build a max-heap in the array (parent ≥ children), then repeatedly swap the root with the last heap element, shrink the heap, and sift the new root down.
* **Binary Search** – on a sorted array compare with the middle and discard half each step; finds the first and last position of a value so duplicates are counted.
* **BST** – every node: left subtree < node < right subtree. Insert/search walk down one path. Duplicates are kept in the same node (as a list of row numbers). A random insertion order gives height ≈ 2·ln n; **sorted insertion order makes a linked list (height = number of distinct keys, search O(n))**, because the tree does not rebalance itself. Menu 10 → option 2 demonstrates this. Self-balancing trees (AVL, Red-Black) fix this.

### Complexity table
| Algorithm | Best | Average | Worst | Extra space | Stable |
|---|---|---|---|---|---|
| Bubble (with early exit) | O(n) | O(n²) | O(n²) | O(1) | Yes |
| Selection | O(n²) | O(n²) | O(n²) | O(1) | No |
| Insertion | O(n) | O(n²) | O(n²) | O(1) | Yes |
| Merge | O(n log n) | O(n log n) | O(n log n) | O(n) | Yes |
| Quick (median-of-3) | O(n log n) | O(n log n) | O(n²) | O(log n) | No |
| Heap | O(n log n) | O(n log n) | O(n log n) | O(1) | No |
| Binary Search | O(1) | O(log n) | O(log n) | O(1) | – |
| BST search / insert | O(1) | O(log n) | O(n) | O(n) tree | – |

## 8. The Java classes (what each file does)
| File | Purpose |
|---|---|
| `Main` | Console menu; loads data, lets you pick the column, calls everything else. |
| `DatasetRecord` | One CSV row: numeric `key`, original `rowNumber`, and the complete original `line`. `less()` defines the order. |
| `CSVReader` | Reads the file (ISO-8859-1 so bytes are copied exactly), splits fields (handles quotes), builds `DatasetRecord`s. |
| `CSVWriter` | Writes sorted files (header + records) and appends rows to the results CSVs. |
| `DatasetAnalyzer` | Counts rows/columns, detects integer/decimal/text columns, missing values, duplicates, min/max, SHA-256; recommends a column. |
| `Sorter` | Tiny interface (`void sort(DatasetRecord[])`) so any sort can be timed the same way. |
| `BubbleSort`, `SelectionSort`, `InsertionSort`, `MergeSort`, `QuickSort`, `HeapSort` | The six algorithms. |
| `BinarySearch` | Binary search on `long[]`, returns first/last index, count and comparisons. |
| `BinarySearchTree` | Manual BST with iterative insert/search/height; duplicates kept in one node. |
| `PerformanceAnalyzer` | Runs and times sorts on fresh copies, verifies results, writes files/CSV rows, prints the comparison. |
| `SelfTest` | 1,100+ automatic checks (all sorts × sizes × data patterns, searches, BST, CSV round trip). |

### Verification done by the program
After every sort: same record count; each original record appears exactly once with its full line unchanged; keys ascending; the written file is re-read and compared with memory; the in-memory original order is unchanged. At exit the SHA-256 of the dataset file is re-checked ("Original dataset file unchanged: true").

## 9. Common errors and troubleshooting
| Problem | Fix |
|---|---|
| `javac is not recognized` / `command not found` | Install a **JDK 21** (not only a JRE) and reopen the terminal. |
| `ERROR: dataset not found` | Run from the project root; the file must be `dataset/original_dataset.csv`. |
| `OutOfMemoryError: Java heap space` | Run with more memory: `java -Xmx3g -cp bin Main`, or close other programs, or use option 13 to use fewer records. |
| `Could not find or load main class Main` | Compile first (`javac -d bin src/*.java`) and run with `-cp bin` from the project root. |
| Bubble/Selection/Insertion seem stuck | They are O(n²) – on 1M records they take many minutes. Wait for the 10-second progress messages, or use option 13 (e.g. 10,000 records). Ctrl+C stops the program. |
| "does not contain an integer" | The chosen column has non-integer values; pick another column. |
| Binary search says "No sorted file found" | Run a sorting option (2–8) first. |
| Times differ between runs | Normal (JIT, CPU frequency, other programs). Use several runs and report the average. |
| VS Code does not show Run button | Install the Extension Pack for Java and open the *folder* (not a single file). |
## Dataset

The dataset is available on Google Drive:

[Download Dataset](https://drive.google.com/file/d/1VJnOomCO-aOCMLEKMYsBUSKtnDgJFS14/view?usp=sharing)
