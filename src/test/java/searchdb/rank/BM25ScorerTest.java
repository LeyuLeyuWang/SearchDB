package searchdb.rank;

import org.junit.jupiter.api.Test;
import searchdb.index.IndexBuilder;
import searchdb.model.Document;
import searchdb.model.SearchHit;
import searchdb.search.RankedIndexSearch;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BM25ScorerTest {
    @Test
    void higherTermFrequencyWinsAtTheSameDocumentLength() {
        var scorer = scorer(doc(2, "index query plan", 3), doc(17, "index index query", 3));
        assertTrue(scorer.score(17, List.of("index")) > scorer.score(2, List.of("index")));
    }

    @Test
    void shorterDocumentWinsAtTheSameTermFrequency() {
        var scorer = scorer(doc(2, "index query", 2), doc(17, "index query database plan", 4));
        assertTrue(scorer.score(2, List.of("index")) > scorer.score(17, List.of("index")));
        double idf = Math.log(1.0 + 0.5 / 2.5);
        double expected = idf * 2.2 / (1.0 + 1.2 * (0.25 + 0.75 * 2.0 / 3.0));
        assertEquals(expected, scorer.score(2, List.of("index")), 1e-12);
    }

    @Test
    void idfUsesDocumentFrequencyAndDetailsSumToTheScore() {
        var scorer = scorer(doc(2, "common rare rare", 3), doc(17, "common", 1), doc(1001, "other", 1));
        assertEquals(Math.log(1.0 + 2.5 / 1.5), scorer.inverseDocumentFrequency("rare"), 1e-12);
        assertEquals(Math.log(1.0 + 1.5 / 2.5), scorer.inverseDocumentFrequency("common"), 1e-12);
        var terms = List.of("rare", "common", "rare");
        var details = scorer.explain(2, terms);
        assertEquals(List.of(1, 2), details.stream().map(BM25Scorer.TermScore::termFrequency).toList());
        assertEquals(List.of(2, 1), details.stream().map(BM25Scorer.TermScore::documentFrequency).toList());
        assertEquals(scorer.score(2, terms), details.stream().mapToDouble(BM25Scorer.TermScore::score).sum(), 1e-12);
    }

    @Test
    void rankingRunsAfterAndAndReturnsHighestScoreFirst() {
        var index = new IndexBuilder().build(List.of(doc(2, "index query extra extra", 4),
                doc(17, "index index query", 3), doc(1001, "index", 1)));
        var search = new RankedIndexSearch(index);
        var hits = search.searchAnd(List.of("index", "query"), 10);
        assertEquals(List.of(17L, 2L), hits.stream().map(SearchHit::docId).toList());
        assertEquals(List.of(hits.getFirst()), search.searchAnd(List.of("query", "index", "index"), 1));
        assertEquals(List.of(), search.searchAnd(List.of("index", "missing"), 10));
    }

    @Test
    void emptyAndTokenlessCorporaHaveNoHits() {
        var builder = new IndexBuilder();
        var empty = builder.build(List.of());
        var tokenless = builder.build(List.of(doc(17, "!", 0)));
        assertEquals(0.0, new CorpusStats(empty).averageDocumentLength());
        assertEquals(0.0, new BM25Scorer(new CorpusStats(tokenless)).score(17, List.of("index")));
        assertEquals(List.of(), new RankedIndexSearch(empty).searchAnd(List.of("index"), 1));
        assertEquals(List.of(), new RankedIndexSearch(tokenless).searchAnd(List.of("index"), 1));
    }

    private static Document doc(long id, String content, int length) {
        return new Document(id, "", content, length);
    }

    private static BM25Scorer scorer(Document... documents) {
        return new BM25Scorer(new CorpusStats(new IndexBuilder().build(List.of(documents))));
    }
}
