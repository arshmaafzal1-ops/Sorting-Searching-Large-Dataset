/**
 * Bubble Sort: repeatedly compare neighbours and swap them if they are in the wrong
 * order. After each pass the largest remaining element "bubbles" to the end.
 * Optimisation: we remember where the last swap happened; everything after that
 * position is already sorted, so the next pass can stop earlier (and the loop ends
 * as soon as a pass makes no swap). Worst/average: O(n^2), best (sorted): O(n).
 */
public final class BubbleSort {
    private BubbleSort() {}

    public static void sort(DatasetRecord[] a) {
        int end = a.length - 1;
        while (end > 0) {
            int lastSwap = 0;
            for (int j = 0; j < end; j++) {
                if (DatasetRecord.less(a[j + 1], a[j])) {
                    DatasetRecord t = a[j];
                    a[j] = a[j + 1];
                    a[j + 1] = t;
                    lastSwap = j;
                }
            }
            end = lastSwap;
        }
    }
}
