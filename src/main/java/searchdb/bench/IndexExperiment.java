package searchdb.bench;

import searchdb.db.DbConfig;
import searchdb.db.DocumentRepository;
import searchdb.index.IndexBuilder;
import searchdb.model.DocumentInput;
import searchdb.model.SearchHit;
import searchdb.search.InMemoryIndexSearch;
import searchdb.search.NaiveSqlSearch;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.Collectors;

/** Reproduces the small v0.2 experiment in a database session's temporary table. */
public final class IndexExperiment {
    private static final int VOCABULARY_SIZE = 200;

    private IndexExperiment() {}

    public static void main(String[] args) throws SQLException, IOException {
        try (var connection = DbConfig.fromEnvironment().connect()) {
            String schema = Files.readString(Path.of("sql/schema_v0.1.sql"));
            try (var statement = connection.createStatement()) {
                statement.execute(schema.replace("CREATE TABLE", "CREATE TEMP TABLE"));
            }
            measure(connection, 1_000);
            measure(connection, 10_000);
        }
    }

    private static void measure(Connection connection, int size) throws SQLException {
        try (var statement = connection.createStatement()) {
            statement.execute("TRUNCATE TABLE pg_temp.documents RESTART IDENTITY");
        }
        var repository = new DocumentRepository(connection);
        var random = new Random(42);
        List<DocumentInput> documents = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            String body = random.ints(32, 0, VOCABULARY_SIZE).mapToObj(n -> "word" + n)
                    .collect(Collectors.joining(" "));
            documents.add(new DocumentInput("Document " + i, body));
        }
        repository.insertAll(documents);
        var loaded = repository.loadDocuments();
        var builder = new IndexBuilder();
        builder.build(loaded);
        long[] buildTimes = new long[5];
        var index = builder.build(List.of());
        for (int i = 0; i < buildTimes.length; i++) {
            long start = System.nanoTime();
            index = builder.build(loaded);
            buildTimes[i] = System.nanoTime() - start;
        }
        long postings = index.terms().stream().mapToLong(index::documentFrequency).sum();
        long estimatedBytes = 32 * postings + 64L * size + 104L * index.terms().size()
                + index.terms().stream().mapToInt(String::length).sum();
        var sql = new NaiveSqlSearch(connection);
        var memory = new InMemoryIndexSearch(index);
        long[] sqlTimes = new long[100];
        long[] memoryTimes = new long[100];
        long[] customRequestTimes = new long[10];
        for (int i = -20; i < sqlTimes.length; i++) {
            var terms = random.ints(2, 0, VOCABULARY_SIZE).mapToObj(n -> "word" + n).toList();
            long start = System.nanoTime();
            var expected = sql.searchAnd(terms, 10);
            long sqlTime = System.nanoTime() - start;
            start = System.nanoTime();
            var actual = memory.searchAnd(terms, 10);
            long memoryTime = System.nanoTime() - start;
            if (!expected.equals(actual)) {
                throw new IllegalStateException("Search modes disagree for " + terms);
            }
            if (i >= 0) {
                sqlTimes[i] = sqlTime;
                memoryTimes[i] = memoryTime;
            }
            if (i >= 0 && i < customRequestTimes.length) {
                start = System.nanoTime();
                var requestIndex = builder.build(repository.loadDocuments());
                var hits = new InMemoryIndexSearch(requestIndex).searchAnd(terms, 10);
                repository.findTitles(hits.stream().map(SearchHit::docId).toList());
                customRequestTimes[i] = System.nanoTime() - start;
            }
        }
        System.out.printf(Locale.ROOT,
                "docs=%d terms=%d postings=%d estimated_index_bytes=%d build_median_ms=%.3f "
                        + "sql_jdbc_median_ms=%.3f memory_core_median_ms=%.3f custom_rebuild_request_median_ms=%.3f%n",
                size, index.terms().size(), postings, estimatedBytes, medianMs(buildTimes),
                medianMs(sqlTimes), medianMs(memoryTimes), medianMs(customRequestTimes));
    }

    private static double medianMs(long[] samples) {
        Arrays.sort(samples);
        int middle = samples.length / 2;
        return (samples[(samples.length - 1) / 2] / 2.0 + samples[middle] / 2.0) / 1_000_000;
    }
}
