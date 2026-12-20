/**
 * Merge Sort (top-down, divide and conquer): split the array in two halves, sort each
 * half recursively, then merge the two sorted halves using a helper array.
 * Always O(n log n) time, O(n) extra space, stable.
 * Optimisation: if the last element of the left half is already smaller than the first
 * element of the right half, the merge step is skipped.
 * Recursion depth is only about log2(n) (~20 for one million records).
 */
public final class MergeSort {
    private MergeSort() {}

    public static void sort(DatasetRecord[] a) {
        if (a.length < 2) {
            return;
        }
        DatasetRecord[] helper = new DatasetRecord[a.length];
        mergeSort(a, helper, 0, a.length - 1);
    }

    private static void mergeSort(DatasetRecord[] a, DatasetRecord[] helper, int lo, int hi) {
        if (lo >= hi) {
            return;
        }
        int mid = (lo + hi) >>> 1;
        mergeSort(a, helper, lo, mid);
        mergeSort(a, helper, mid + 1, hi);
        if (!DatasetRecord.less(a[mid + 1], a[mid])) {
            return; // halves are already in order
        }
        merge(a, helper, lo, mid, hi);
    }

    private static void merge(DatasetRecord[] a, DatasetRecord[] helper, int lo, int mid, int hi) {
        System.arraycopy(a, lo, helper, lo, hi - lo + 1); // plain copy, not a sort
        int i = lo;       // reads the left half
        int j = mid + 1;  // reads the right half
        for (int k = lo; k <= hi; k++) {
            if (i > mid) {
                a[k] = helper[j++];
            } else if (j > hi) {
                a[k] = helper[i++];
            } else if (DatasetRecord.less(helper[j], helper[i])) {
                a[k] = helper[j++];
            } else {
                a[k] = helper[i++];
            }
        }
    }
}
