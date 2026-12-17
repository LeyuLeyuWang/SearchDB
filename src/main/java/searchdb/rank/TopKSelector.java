package searchdb.rank;

import searchdb.model.SearchHit;

import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.PriorityQueue;

public final class TopKSelector {
    static final Comparator<SearchHit> BEST_FIRST = Comparator.comparingDouble(SearchHit::score)
            .reversed().thenComparingLong(SearchHit::docId);

    private TopKSelector() {}

    public static List<SearchHit> select(Iterator<SearchHit> candidates, int k) {
        return select(candidates, k, BEST_FIRST);
    }

    static List<SearchHit> select(Iterator<SearchHit> candidates, int k, Comparator<SearchHit> bestFirst) {
        if (k < 1) {
            throw new IllegalArgumentException("K must be positive.");
        }
        var kept = new PriorityQueue<>(bestFirst.reversed());
        while (candidates.hasNext()) {
            SearchHit hit = candidates.next();
            if (kept.size() < k) {
                kept.add(hit);
            } else if (bestFirst.compare(hit, kept.element()) < 0) {
                kept.remove();
                kept.add(hit);
            }
        }
        return kept.stream().sorted(bestFirst).toList();
    }
}
