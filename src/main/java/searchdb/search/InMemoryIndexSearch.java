package searchdb.search;

import searchdb.index.Intersections;
import searchdb.index.InvertedIndex;
import searchdb.model.Posting;
import searchdb.model.SearchHit;
import searchdb.tokenize.QueryParser;

import java.util.List;

public final class InMemoryIndexSearch implements SearchEngine {
    private final InvertedIndex index;

    public InMemoryIndexSearch(InvertedIndex index) {
        this.index = index;
    }

    @Override
    public List<SearchHit> searchAnd(List<String> terms, int topK) {
        QueryParser.validateTopK(topK);
        return candidates(QueryParser.validateAndTerms(terms)).stream()
                .limit(topK)
                .map(posting -> new SearchHit(posting.docId(), 0.0))
                .toList();
    }

    List<Posting> candidates(List<String> uniqueTerms) {
        List<Posting> matches = index.postings(uniqueTerms.getFirst());
        for (int i = 1; i < uniqueTerms.size() && !matches.isEmpty(); i++) {
            matches = Intersections.mergeAnd(matches, index.postings(uniqueTerms.get(i)));
        }
        return matches;
    }
}
