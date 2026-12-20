/**
 * Selection Sort: for position i, find the smallest element in a[i..n-1] and swap it
 * into position i. Always does about n^2/2 comparisons (even if already sorted) but
 * only n-1 swaps at most. Time O(n^2), extra space O(1). Not stable by itself
 * (our tie-breaker on rowNumber makes the final order deterministic anyway).
 */
public final class SelectionSort {
    private SelectionSort() {}

    public static void sort(DatasetRecord[] a) {
        int n = a.length;
        for (int i = 0; i < n - 1; i++) {
            int min = i;
            for (int j = i + 1; j < n; j++) {
                if (DatasetRecord.less(a[j], a[min])) {
                    min = j;
                }
            }
            if (min != i) {
                DatasetRecord t = a[i];
                a[i] = a[min];
                a[min] = t;
            }
        }
    }
}
