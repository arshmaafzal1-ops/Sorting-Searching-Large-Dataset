/** Common shape of the six sorting classes so PerformanceAnalyzer can time any of them. */
@FunctionalInterface
public interface Sorter {
    void sort(DatasetRecord[] records);
}
