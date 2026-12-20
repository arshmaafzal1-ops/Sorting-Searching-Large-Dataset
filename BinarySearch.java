/**
 * Binary Search on a SORTED array of long values (ascending, duplicates allowed).
 *
 * Idea: look at the middle element. If it is smaller than the target, the target can only
 * be in the right half; if it is larger, only in the left half. Each step halves the
 * search area, so at most about log2(n) + 1 comparisons are needed: O(log n).
 *
 * Because the data contains duplicate values, we find the FIRST position of the value
 * (lower bound) and the LAST position (upper bound). All records between them share the
 * same key, so we can tell the user how many records match.
 */
public final class BinarySearch {
    private BinarySearch() {}

    public static final class Result {
        public final boolean found;
        public final int firstIndex;   // 0-based index of first match, -1 if not found
        public final int lastIndex;    // 0-based index of last match, -1 if not found
        public final int comparisons;

        Result(boolean found, int firstIndex, int lastIndex, int comparisons) {
            this.found = found;
            this.firstIndex = firstIndex;
            this.lastIndex = lastIndex;
            this.comparisons = comparisons;
        }

        public int occurrences() {
            return found ? lastIndex - firstIndex + 1 : 0;
        }
    }

    public static Result search(long[] keys, long target) {
        int comparisons = 0;

        // 1) lower bound: first index whose value is >= target
        int lo = 0;
        int hi = keys.length;           // search area is [lo, hi)
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            comparisons++;
            if (keys[mid] < target) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        int first = lo;
        if (first == keys.length || keys[first] != target) {
            return new Result(false, -1, -1, comparisons + 1);
        }

        // 2) upper bound: first index whose value is > target
        lo = first;
        hi = keys.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            comparisons++;
            if (keys[mid] <= target) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return new Result(true, first, lo - 1, comparisons);
    }

    /** True if keys are in non-decreasing order (needed before binary search is valid). */
    public static boolean isSorted(long[] keys) {
        for (int i = 1; i < keys.length; i++) {
            if (keys[i - 1] > keys[i]) {
                return false;
            }
        }
        return true;
    }
}
