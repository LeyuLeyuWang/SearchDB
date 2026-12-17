package searchdb.search;

import searchdb.index.InvertedIndex;
import searchdb.model.SearchHit;
import searchdb.rank.BM25Scorer;
import searchdb.rank.CorpusStats;
import searchdb.rank.TopKSelector;
import searchdb.tokenize.QueryParser;

import java.util.List;

public final class RankedIndexSearch implements SearchEngine {
    private final InMemoryIndexSearch matcher;
    private final BM25Scorer scorer;

    public RankedIndexSearch(InvertedIndex index) {
        matcher = new InMemoryIndexSearch(index);
        scorer = new BM25Scorer(new CorpusStats(index));
    }

    @Override
    public List<SearchHit> searchAnd(List<String> terms, int topK) {
        QueryParser.validateTopK(topK);
        var uniqueTerms = QueryParser.validateAndTerms(terms);
        var matches = matcher.candidates(uniqueTerms);
        if (matches.isEmpty()) {
            return List.of();
        }
        var score = scorer.prepare(uniqueTerms);
        var scored = matches.stream()
                .map(posting -> new SearchHit(posting.docId(), score.applyAsDouble(posting.docId())));
        return TopKSelector.select(scored.iterator(), topK);
    }

    public List<BM25Scorer.TermScore> explain(long docId, List<String> terms) {
        return scorer.explain(docId, terms);
    }
}
