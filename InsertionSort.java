/**
 * Insertion Sort: keep the left part of the array sorted. Take the next element and
 * shift larger elements one step right until its correct place is found, then insert
 * it. Worst/average O(n^2), best case (already sorted) O(n). Stable, O(1) space.
 * It is also used by QuickSort for very small sub-arrays.
 */
public final class InsertionSort {
    private InsertionSort() {}

    public static void sort(DatasetRecord[] a) {
        sortRange(a, 0, a.length - 1);
    }

    /** Sorts a[lo..hi] (both inclusive). */
    static void sortRange(DatasetRecord[] a, int lo, int hi) {
        for (int i = lo + 1; i <= hi; i++) {
            DatasetRecord item = a[i];
            int j = i - 1;
            while (j >= lo && DatasetRecord.less(item, a[j])) {
                a[j + 1] = a[j];
                j--;
            }
            a[j + 1] = item;
        }
    }
}
