package searchdb;

import org.junit.jupiter.api.Test;
import searchdb.index.IndexBuilder;
import searchdb.index.Intersections;
import searchdb.model.Document;
import searchdb.model.Posting;
import searchdb.model.SearchHit;
import searchdb.search.InMemoryIndexSearch;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InMemoryIndexSearchTest {
    @Test
    void buildsSortedImmutablePostingsAndCountsRepeatedWords() {
        var index = new IndexBuilder().build(List.of(
                new Document(1001, "Database", "index", 2),
                new Document(2, "INDEX", "index index", 3),
                new Document(17, "", "", 0)));
        assertEquals(List.of(new Posting(2, 3, List.of()), new Posting(1001, 1, List.of())),
                index.postings("index"));
        assertEquals(2, index.documentFrequency("index"));
        assertEquals(3, index.docCount());
        assertEquals(3, index.docLength(2));
        assertEquals(0, index.docLength(17));
        assertEquals(0, index.documentFrequency("absent"));
        assertThrows(UnsupportedOperationException.class, () -> index.postings("index").clear());
        assertThrows(UnsupportedOperationException.class, () -> index.terms().clear());
    }

    @Test
    void rejectsDuplicateDocumentIds() {
        var doc = new Document(2, "index", "", 1);
        assertThrows(IllegalArgumentException.class, () -> new IndexBuilder().build(List.of(doc, doc)));
    }

    @Test
    void mergesEmptyDisjointEqualAndUnevenListsWithGaps() {
        var left = postings(2, 17, 1001);
        assertEquals(List.of(), Intersections.mergeAnd(left, List.of()));
        assertEquals(List.of(), Intersections.mergeAnd(List.of(), left));
        assertEquals(List.of(), Intersections.mergeAnd(left, postings(3, 19, 1000)));
        assertEquals(left, Intersections.mergeAnd(left, left));
        assertEquals(postings(17), Intersections.mergeAnd(left, postings(17)));
        assertEquals(postings(2, 1001), Intersections.mergeAnd(left, postings(2, 3, 1001)));
    }

    @Test
    void searchesInAscendingOrderWithDuplicateOrMissingTerms() {
        var index = new IndexBuilder().build(List.of(
                new Document(1001, "database index", "", 2),
                new Document(17, "database", "", 1),
                new Document(2, "database", "index", 2)));
        var search = new InMemoryIndexSearch(index);
        assertEquals(List.of(new SearchHit(2, 0.0), new SearchHit(1001, 0.0)),
                search.searchAnd(List.of("database", "index", "index"), 10));
        assertEquals(List.of(new SearchHit(2, 0.0)), search.searchAnd(List.of("database", "index"), 1));
        assertEquals(List.of(), search.searchAnd(List.of("database", "nonexistent"), 10));
        assertThrows(IllegalArgumentException.class, () -> search.searchAnd(List.of(), 10));
    }

    private static List<Posting> postings(long... ids) {
        return Arrays.stream(ids).mapToObj(id -> new Posting(id, 1, List.of())).toList();
    }
}
