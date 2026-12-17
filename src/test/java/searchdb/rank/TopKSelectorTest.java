package searchdb.rank;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import searchdb.model.SearchHit;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TopKSelectorTest {
    private static final Comparator<SearchHit> SORT_ORDER = (left, right) -> {
        int score = Double.compare(right.score(), left.score());
        return score == 0 ? Long.compare(left.docId(), right.docId()) : score;
    };

    @Test
    void keepsLowestIdAmongEqualScoresAndHandlesBoundaries() {
        var hits = List.of(new SearchHit(1001, 2), new SearchHit(17, 3), new SearchHit(2, 3));
        assertEquals(List.of(hits.get(2)), TopKSelector.select(hits.iterator(), 1));
        assertEquals(List.of(hits.get(2), hits.get(1)), TopKSelector.select(hits.iterator(), 2));
        assertEquals(List.of(hits.get(2), hits.get(1), hits.get(0)), TopKSelector.select(hits.iterator(), 10));
        assertEquals(List.of(), TopKSelector.select(Collections.emptyIterator(), 1));
        assertThrows(IllegalArgumentException.class, () -> TopKSelector.select(hits.iterator(), 0));
    }

    @Test
    void matchesFullSortOnTenThousandCandidatesIncludingTies() {
        var hits = sample();
        for (int k : new int[]{1, 10, 100, 999, 10_001}) {
            assertEquals(fullSort(hits, k, SORT_ORDER), TopKSelector.select(hits.iterator(), k));
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "searchdb.topkExperiment", matches = "true")
    void measuresHeapAndFullSortOnIdenticalInputs() {
        var hits = sample();
        for (int k : new int[]{1, 10, 100, 1_000}) {
            var sort = new CountingOrder();
            var heap = new CountingOrder();
            var expected = fullSort(hits, k, sort);
            assertEquals(expected, TopKSelector.select(hits.iterator(), k, heap));
            long[] sortTimes = new long[31];
            long[] heapTimes = new long[31];
            for (int i = -30; i < sortTimes.length; i++) {
                long sortTime;
                long heapTime;
                if (i % 2 == 0) {
                    sortTime = time(() -> fullSort(hits, k, SORT_ORDER), expected);
                    heapTime = time(() -> TopKSelector.select(hits.iterator(), k), expected);
                } else {
                    heapTime = time(() -> TopKSelector.select(hits.iterator(), k), expected);
                    sortTime = time(() -> fullSort(hits, k, SORT_ORDER), expected);
                }
                if (i >= 0) {
                    sortTimes[i] = sortTime;
                    heapTimes[i] = heapTime;
                }
            }
            Arrays.sort(sortTimes);
            Arrays.sort(heapTimes);
            System.out.printf(Locale.ROOT,
                    "candidates=%d k=%d sort_us=%.3f heap_us=%.3f sort_comparisons=%d heap_comparisons=%d "
                            + "sort_retained_entries=%d heap_retained_entries=%d%n",
                    hits.size(), k, sortTimes[15] / 1_000.0, heapTimes[15] / 1_000.0,
                    sort.comparisons, heap.comparisons, hits.size(), k);
        }
    }

    private static List<SearchHit> sample() {
        var random = new Random(42);
        List<SearchHit> hits = new ArrayList<>();
        for (int i = 0; i < 10_000; i++) {
            hits.add(new SearchHit(2L * i + 1, random.nextInt(128) / 10.0));
        }
        Collections.shuffle(hits, random);
        return hits;
    }

    private static List<SearchHit> fullSort(List<SearchHit> hits, int k, Comparator<SearchHit> order) {
        var sorted = new ArrayList<>(hits);
        sorted.sort(order);
        return List.copyOf(sorted.subList(0, Math.min(sorted.size(), k)));
    }

    private static long time(java.util.function.Supplier<List<SearchHit>> operation, List<SearchHit> expected) {
        long start = System.nanoTime();
        var result = operation.get();
        long elapsed = System.nanoTime() - start;
        assertEquals(expected, result);
        return elapsed;
    }

    private static final class CountingOrder implements Comparator<SearchHit> {
        private long comparisons;

        @Override
        public int compare(SearchHit left, SearchHit right) {
            comparisons++;
            return SORT_ORDER.compare(left, right);
        }
    }
}
