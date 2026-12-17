package searchdb;

import searchdb.db.DocumentRepository;
import searchdb.index.IndexBuilder;
import searchdb.model.SearchHit;
import searchdb.rank.BM25Scorer.TermScore;
import searchdb.search.InMemoryIndexSearch;
import searchdb.search.NaiveSqlSearch;
import searchdb.search.RankedIndexSearch;
import searchdb.search.SearchEngine;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class SearchRunner {
    enum Mode {
        SQL("SQL baseline"),
        INDEX("Inverted index"),
        BM25("BM25 ranking");

        private final String label;

        Mode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    record Result(List<SearchHit> hits, Map<Long, String> titles, Map<Long, List<TermScore>> explanations) {}

    private SearchRunner() {}

    static Result run(Connection connection, Mode mode, List<String> terms, int topK, boolean showSqlTitles,
                      boolean explain) throws SQLException {
        if (mode == Mode.SQL && !showSqlTitles) {
            var hits = new NaiveSqlSearch(connection).searchAnd(terms, topK);
            return new Result(hits, Map.of(), Map.of());
        }

        // Match documents and read titles from the same database snapshot.
        connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
        connection.setReadOnly(true);
        connection.setAutoCommit(false);
        var repository = new DocumentRepository(connection);
        SearchEngine engine = switch (mode) {
            case SQL -> new NaiveSqlSearch(connection);
            case INDEX -> new InMemoryIndexSearch(new IndexBuilder().build(repository.loadDocuments()));
            case BM25 -> new RankedIndexSearch(new IndexBuilder().build(repository.loadDocuments()));
        };
        var hits = engine.searchAnd(terms, topK);
        var titles = repository.findTitles(hits.stream().map(SearchHit::docId).toList());
        connection.commit();

        Map<Long, List<TermScore>> explanations = new HashMap<>();
        if (explain && engine instanceof RankedIndexSearch ranked) {
            for (var hit : hits) {
                explanations.put(hit.docId(), ranked.explain(hit.docId(), terms));
            }
        }
        return new Result(hits, titles, explanations);
    }
}
