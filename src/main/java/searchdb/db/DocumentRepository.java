package searchdb.db;

import searchdb.model.Document;
import searchdb.model.DocumentInput;
import searchdb.tokenize.Tokenizer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class DocumentRepository {
    private static final String INSERT_SQL = """
            INSERT INTO documents (title, content, normalized_text, doc_length)
            VALUES (?, ?, ?, ?)
            """;

    private final Connection connection;

    public DocumentRepository(Connection connection) {
        this.connection = connection;
    }

    public void insert(DocumentInput document) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_SQL)) {
            bindDocument(statement, document);
            statement.executeUpdate();
        }
    }

    /** The caller owns the transaction. An import should commit the batch as a unit. */
    public void insertAll(List<DocumentInput> documents) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_SQL)) {
            for (DocumentInput document : documents) {
                bindDocument(statement, document);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    public List<Document> loadDocuments() throws SQLException {
        try (var statement = connection.prepareStatement(
                "SELECT id, title, content, doc_length FROM documents ORDER BY id");
             var rows = statement.executeQuery()) {
            List<Document> documents = new ArrayList<>();
            while (rows.next()) {
                documents.add(new Document(rows.getLong("id"), rows.getString("title"),
                        rows.getString("content"), rows.getInt("doc_length")));
            }
            return documents;
        }
    }

    public Map<Long, String> findTitles(List<Long> ids) throws SQLException {
        if (ids.isEmpty()) {
            return Map.of();
        }
        String sql = "SELECT id, title FROM documents WHERE id IN (?" + ", ?".repeat(ids.size() - 1) + ")";
        try (var statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < ids.size(); i++) {
                statement.setLong(i + 1, ids.get(i));
            }
            try (var rows = statement.executeQuery()) {
                Map<Long, String> titles = new HashMap<>();
                while (rows.next()) {
                    titles.put(rows.getLong("id"), rows.getString("title"));
                }
                return titles;
            }
        }
    }

    private static void bindDocument(PreparedStatement statement, DocumentInput document)
            throws SQLException {
        var normalized = Tokenizer.normalizeDocument(document.title(), document.content());
        statement.setString(1, document.title());
        statement.setString(2, document.content());
        statement.setString(3, normalized.text());
        statement.setInt(4, normalized.length());
    }
}
