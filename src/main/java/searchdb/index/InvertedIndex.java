package searchdb.index;

import searchdb.model.Posting;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class InvertedIndex {
    private final Map<String, List<Posting>> postingsByTerm;
    private final Map<Long, Integer> docLengths;

    InvertedIndex(Map<String, List<Posting>> postingsByTerm, Map<Long, Integer> docLengths) {
        this.postingsByTerm = Map.copyOf(postingsByTerm);
        this.docLengths = Map.copyOf(docLengths);
    }

    public List<Posting> postings(String term) {
        return postingsByTerm.getOrDefault(term, List.of());
    }

    public int documentFrequency(String term) {
        return postings(term).size();
    }

    public int docCount() {
        return docLengths.size();
    }

    public long totalDocumentLength() {
        return docLengths.values().stream().mapToLong(Integer::longValue).sum();
    }

    public int termFrequency(String term, long docId) {
        List<Posting> list = postings(term);
        int left = 0;
        int right = list.size() - 1;
        while (left <= right) {
            int middle = left + (right - left) / 2;
            Posting posting = list.get(middle);
            if (posting.docId() == docId) {
                return posting.termFrequency();
            }
            if (posting.docId() < docId) {
                left = middle + 1;
            } else {
                right = middle - 1;
            }
        }
        return 0;
    }

    public int docLength(long docId) {
        Integer length = docLengths.get(docId);
        if (length == null) {
            throw new IllegalArgumentException("Unknown document ID: " + docId);
        }
        return length;
    }

    public Set<String> terms() {
        return postingsByTerm.keySet();
    }
}
