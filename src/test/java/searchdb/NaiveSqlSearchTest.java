package searchdb;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import searchdb.db.DbConfig;
import searchdb.db.DocumentRepository;
import searchdb.db.FixtureReader;
import searchdb.index.IndexBuilder;
import searchdb.model.DocumentInput;
import searchdb.model.SearchHit;
import searchdb.search.NaiveSqlSearch;
import searchdb.search.InMemoryIndexSearch;
import searchdb.search.RankedIndexSearch;
import searchdb.search.SearchEngine;
import searchdb.tokenize.QueryParser;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfSystemProperty(named = "searchdb.integration", matches = "true")
class NaiveSqlSearchTest {
    private static Connection connection;
    private static SearchEngine search;

    @BeforeAll
    static void loadDocuments() throws Exception {
        connection = DbConfig.fromEnvironment().connect();
        assertTrue(connection.getMetaData().getDatabaseMajorVersion() >= 16);
        String schema = Files.readString(Path.of("sql", "schema_v0.1.sql"));
        try (var statement = connection.createStatement()) {
            // The test table shadows any permanent documents table for this connection only.
            statement.execute(schema.replace("CREATE TABLE", "CREATE TEMP TABLE"));
        }
        var repository = new DocumentRepository(connection);
        repository.insertAll(FixtureReader.read(Path.of("data", "fixtures.tsv")));
        repository.insert(new DocumentInput("", "..."));
        repository.insert(new DocumentInput("Data", "base"));
        search = new NaiveSqlSearch(connection);
    }

    @AfterAll
    static void closeConnection() throws Exception {
        if (connection != null) {
            connection.close();
        }
    }

    @Test
    void matchesWholeWordsIgnoringCase() {
        assertEquals(List.of(1L, 2L, 3L, 7L, 19L, 20L), ids("DATAbase", 100));
        assertEquals(List.of(4L, 22L), ids("data", 100));
        assertEquals(List.of(), ids("missing", 100));
    }

    @Test
    void requiresAllDistinctWordsAndLimitsByAscendingId() {
        assertEquals(List.of(1L, 3L, 7L, 20L), ids("database index", 100));
        assertEquals(List.of(1L, 3L), ids("index database", 2));
        assertEquals(ids("database", 100), ids("database database", 100));
        assertEquals(List.of(new SearchHit(1, 0.0)), search.searchAnd(List.of("database"), 1));
    }

    @Test
    void bindsTokensFromSqlLookingInputWithoutChangingTheTable() throws Exception {
        assertEquals(List.of(), ids("Robert'); DROP TABLE documents; --", 10));
        try (var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT count(*) FROM documents")) {
            assertTrue(rows.next());
            assertEquals(22, rows.getInt(1));
        }
        assertEquals(List.of(1L, 3L, 7L, 20L), ids("database index", 10));
    }

    @Test
    void verifiesStoredDerivedData() throws Exception {
        try (var statement = connection.createStatement();
             var rows = statement.executeQuery("""
                     SELECT normalized_text, doc_length FROM documents WHERE id IN (19, 21, 22) ORDER BY id
                     """)) {
            assertTrue(rows.next());
            assertEquals(" repeated terms database database database is one query term ", rows.getString(1));
            assertEquals(9, rows.getInt(2));
            assertTrue(rows.next());
            assertEquals(" ", rows.getString(1));
            assertEquals(0, rows.getInt(2));
            assertTrue(rows.next());
            assertEquals(" data base ", rows.getString(1));
            assertEquals(2, rows.getInt(2));
        }
    }

    @Test
    void rejectsInvalidInputFromDirectCallers() {
        assertThrows(IllegalArgumentException.class, () -> search.searchAnd(List.of(), 10));
        assertThrows(IllegalArgumentException.class, () -> search.searchAnd(List.of("database"), 0));
        assertThrows(IllegalArgumentException.class, () -> search.searchAnd(List.of("%"), 10));
    }

    @Test
    void customAndMatchesSqlForOneHundredSeededQueries() throws Exception {
        var repository = new DocumentRepository(connection);
        var index = new IndexBuilder().build(repository.loadDocuments());
        var custom = new InMemoryIndexSearch(index);
        var ranked = new RankedIndexSearch(index);
        var vocabulary = List.of("database", "index", "data", "base", "rows", "a", "search", "nonexistent");
        var random = new Random(42);
        for (int i = 0; i < 100; i++) {
            var words = random.ints(1 + random.nextInt(3), 0, vocabulary.size())
                    .mapToObj(vocabulary::get).toList();
            var expected = search.searchAnd(words, 100).stream().map(SearchHit::docId).collect(Collectors.toSet());
            var actual = custom.searchAnd(words, 100).stream().map(SearchHit::docId).collect(Collectors.toSet());
            assertEquals(expected, actual, words.toString());
            var rankedIds = ranked.searchAnd(words, 100).stream().map(SearchHit::docId).collect(Collectors.toSet());
            assertEquals(expected, rankedIds, words.toString());
        }
        assertEquals(Map.of(7L, "Database, index!", 9L, "Concurrency Control"),
                repository.findTitles(List.of(9L, 7L)));
    }

    private static List<Long> ids(String query, int topK) {
        return search.searchAnd(QueryParser.parseAnd(query), topK).stream().map(SearchHit::docId).toList();
    }
}
