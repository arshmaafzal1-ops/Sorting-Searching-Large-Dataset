/**
 * Heap Sort: 1) turn the array into a max-heap (every parent >= its children),
 * 2) repeatedly swap the root (largest) with the last element of the heap, shrink the
 * heap by one and "sift down" the new root to restore the heap property.
 * Always O(n log n) time, O(1) extra space, not stable (our rowNumber tie-breaker
 * still gives the same final order as the other algorithms).
 * Array layout: children of index i are 2i+1 and 2i+2.
 */
public final class HeapSort {
    private HeapSort() {}

    public static void sort(DatasetRecord[] a) {
        int n = a.length;
        for (int i = n / 2 - 1; i >= 0; i--) {
            siftDown(a, i, n);
        }
        for (int end = n - 1; end > 0; end--) {
            DatasetRecord t = a[0];
            a[0] = a[end];
            a[end] = t;
            siftDown(a, 0, end);
        }
    }

    /** Moves a[i] down until the max-heap property holds inside a[0..size-1]. */
    private static void siftDown(DatasetRecord[] a, int i, int size) {
        DatasetRecord item = a[i];
        while (true) {
            int child = 2 * i + 1;
            if (child >= size) {
                break;
            }
            if (child + 1 < size && DatasetRecord.less(a[child], a[child + 1])) {
                child++; // pick the larger child
            }
            if (DatasetRecord.less(item, a[child])) {
                a[i] = a[child];
                i = child;
            } else {
                break;
            }
        }
        a[i] = item;
    }
}
