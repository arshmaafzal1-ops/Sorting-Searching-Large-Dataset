/**
 * One row of the CSV file.
 *
 * We keep the WHOLE original line as text ("line") so that no column is ever lost
 * or changed, and we also keep the numeric sort key that was extracted from the
 * chosen column. Sorting moves whole DatasetRecord objects, so every record stays
 * together with all of its other columns.
 *
 * "rowNumber" is the 0-based position of the record in the ORIGINAL file.
 * It is used as a tie-breaker when two records have the same key (duplicates):
 *     record A comes before record B  if  A.key < B.key
 *                                      or (A.key == B.key and A.rowNumber < B.rowNumber)
 * This makes the order a strict total order, so all six algorithms produce the
 * exact same output file (stable order for duplicates).
 */
public final class DatasetRecord {
    public final long key;
    public final int rowNumber;
    public final String line;

    public DatasetRecord(long key, int rowNumber, String line) {
        this.key = key;
        this.rowNumber = rowNumber;
        this.line = line;
    }

    /** True if a must be placed before b in the ascending order. */
    public static boolean less(DatasetRecord a, DatasetRecord b) {
        return a.key < b.key || (a.key == b.key && a.rowNumber < b.rowNumber);
    }
}
