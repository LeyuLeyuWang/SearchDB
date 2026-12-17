package searchdb.search;

import searchdb.model.SearchHit;
import searchdb.tokenize.QueryParser;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class NaiveSqlSearch implements SearchEngine {
    private final Connection connection;

    public NaiveSqlSearch(Connection connection) {
        this.connection = connection;
    }

    @Override
    public List<SearchHit> searchAnd(List<String> terms, int topK) {
        QueryParser.validateTopK(topK);
        List<String> uniqueTerms = QueryParser.validateAndTerms(terms);
        String sql = "SELECT id FROM documents WHERE normalized_text LIKE ?"
                + " AND normalized_text LIKE ?".repeat(uniqueTerms.size() - 1)
                + " ORDER BY id ASC LIMIT ?";

        try (var statement = connection.prepareStatement(sql)) {
            int parameter = 1;
            for (String term : uniqueTerms) {
                statement.setString(parameter++, "% " + term + " %");
            }
            statement.setInt(parameter, topK);
            try (var rows = statement.executeQuery()) {
                List<SearchHit> hits = new ArrayList<>();
                while (rows.next()) {
                    hits.add(new SearchHit(rows.getLong("id"), 0.0));
                }
                return List.copyOf(hits);
            }
        } catch (SQLException failure) {
            throw new SearchException(failure);
        }
    }
}
