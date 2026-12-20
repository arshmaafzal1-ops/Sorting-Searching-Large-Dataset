import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Binary Search Tree written by hand (no TreeMap / TreeSet).
 *
 * Rule: for every node, all keys in its LEFT subtree are smaller and all keys in its
 * RIGHT subtree are larger. Searching follows one path from the root down, so the cost
 * is the height of the tree.
 *
 * Duplicates: equal keys are NOT inserted as new nodes. The existing node remembers the
 * row numbers of every record with that key, so one node = one distinct key.
 *
 * Unbalanced trees: this tree does NOT rebalance itself. If keys arrive in random
 * order the height is about 2*ln(n) (O(log n)), but if they arrive already sorted the tree
 * degenerates into a linked list of height n and insert/search become O(n).
 *
 * insert, search and height are iterative (loops, not recursion), so even a completely
 * degenerate tree cannot cause a StackOverflowError.
 */
public final class BinarySearchTree {

    private static final class Node {
        final long key;
        final int firstRow;
        ArrayList<Integer> moreRows;   // only created if the key occurs more than once
        Node left;
        Node right;

        Node(long key, int row) {
            this.key = key;
            this.firstRow = row;
        }
    }

    public static final class SearchResult {
        public final boolean found;
        public final List<Integer> rows;   // original row numbers of all matching records
        public final int comparisons;

        SearchResult(boolean found, List<Integer> rows, int comparisons) {
            this.found = found;
            this.rows = rows;
            this.comparisons = comparisons;
        }

        public int occurrences() {
            return rows.size();
        }
    }

    private Node root;
    private int distinctKeys;
    private int totalInserted;

    public void insert(long key, int row) {
        totalInserted++;
        if (root == null) {
            root = new Node(key, row);
            distinctKeys++;
            return;
        }
        Node cur = root;
        while (true) {
            if (key < cur.key) {
                if (cur.left == null) {
                    cur.left = new Node(key, row);
                    distinctKeys++;
                    return;
                }
                cur = cur.left;
            } else if (key > cur.key) {
                if (cur.right == null) {
                    cur.right = new Node(key, row);
                    distinctKeys++;
                    return;
                }
                cur = cur.right;
            } else {                      // duplicate key
                if (cur.moreRows == null) {
                    cur.moreRows = new ArrayList<>(2);
                }
                cur.moreRows.add(row);
                return;
            }
        }
    }

    public SearchResult search(long key) {
        Node cur = root;
        int comparisons = 0;
        while (cur != null) {
            comparisons++;
            if (key < cur.key) {
                cur = cur.left;
            } else if (key > cur.key) {
                cur = cur.right;
            } else {
                List<Integer> rows = new ArrayList<>();
                rows.add(cur.firstRow);
                if (cur.moreRows != null) {
                    rows.addAll(cur.moreRows);
                }
                return new SearchResult(true, rows, comparisons);
            }
        }
        return new SearchResult(false, new ArrayList<>(), comparisons);
    }

    /** Height = number of nodes on the longest root-to-leaf path (0 for an empty tree). */
    public int height() {
        if (root == null) {
            return 0;
        }
        int h = 0;
        ArrayDeque<Node> level = new ArrayDeque<>();
        level.add(root);
        while (!level.isEmpty()) {
            h++;
            for (int i = level.size(); i > 0; i--) {
                Node n = level.poll();
                if (n.left != null) level.add(n.left);
                if (n.right != null) level.add(n.right);
            }
        }
        return h;
    }

    public int distinctKeys() { return distinctKeys; }

    public int totalInserted() { return totalInserted; }

    /** Smallest possible height of any binary tree holding this many nodes. */
    public static int idealHeight(int nodes) {
        int h = 0;
        long capacity = 0;
        long levelSize = 1;
        while (capacity < nodes) {
            capacity += levelSize;
            levelSize *= 2;
            h++;
        }
        return h;
    }
}
