/**
 * Quick Sort (divide and conquer): choose a pivot, partition the array so that smaller
 * elements are on the left and larger ones on the right, then sort both sides.
 * Optimisations (all still Quick Sort):
 *  - median-of-three pivot (first, middle, last) avoids the O(n^2) worst case on
 *    already sorted / reverse sorted input;
 *  - always recurse into the smaller part and loop on the larger part, so the
 *    recursion depth stays O(log n) and no StackOverflowError can happen;
 *  - tiny partitions (< 16 elements) are finished with insertion sort.
 * Average O(n log n), worst case O(n^2) (very unlikely), O(log n) extra stack space.
 */
public final class QuickSort {
    private static final int CUTOFF = 16;

    private QuickSort() {}

    public static void sort(DatasetRecord[] a) {
        quickSort(a, 0, a.length - 1);
    }

    private static void quickSort(DatasetRecord[] a, int lo, int hi) {
        while (hi - lo + 1 > CUTOFF) {
            int p = partition(a, lo, hi);
            if (p - lo < hi - p) {
                quickSort(a, lo, p - 1);
                lo = p + 1;
            } else {
                quickSort(a, p + 1, hi);
                hi = p - 1;
            }
        }
        InsertionSort.sortRange(a, lo, hi);
    }

    /** Median-of-three partition. Returns the final index of the pivot. */
    private static int partition(DatasetRecord[] a, int lo, int hi) {
        int mid = (lo + hi) >>> 1;
        // order a[lo] <= a[mid] <= a[hi]
        if (DatasetRecord.less(a[mid], a[lo])) swap(a, mid, lo);
        if (DatasetRecord.less(a[hi], a[lo])) swap(a, hi, lo);
        if (DatasetRecord.less(a[hi], a[mid])) swap(a, hi, mid);
        // hide the pivot (median) next to the end
        swap(a, mid, hi - 1);
        DatasetRecord pivot = a[hi - 1];
        int i = lo;
        int j = hi - 1;
        while (true) {
            while (DatasetRecord.less(a[++i], pivot)) { /* move right */ }
            while (DatasetRecord.less(pivot, a[--j])) { /* move left */ }
            if (i >= j) {
                break;
            }
            swap(a, i, j);
        }
        swap(a, i, hi - 1); // put the pivot in its final place
        return i;
    }

    private static void swap(DatasetRecord[] a, int i, int j) {
        DatasetRecord t = a[i];
        a[i] = a[j];
        a[j] = t;
    }
}
