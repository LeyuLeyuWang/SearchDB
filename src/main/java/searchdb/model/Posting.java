package searchdb.model;

import java.util.List;

public record Posting(long docId, int termFrequency, List<Integer> positions) {
    public Posting {
        if (termFrequency <= 0) {
            throw new IllegalArgumentException("Term frequency must be positive.");
        }
        positions = List.copyOf(positions);
    }
}
