package searchdb;

import searchdb.db.DbConfig;
import searchdb.db.DocumentRepository;
import searchdb.db.FixtureReader;
import searchdb.search.SearchException;
import searchdb.tokenize.QueryParser;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class Main {
    private static final String USAGE = """
            Usage:
              gui
              search --mode=naive --query="database index" --topK=10
              search --mode=custom --query="database index" --topK=10
              search --mode=custom --ranking=id --query="database index" --topK=10
              search --mode=custom --query="database index" --explain-score
              import --file=data/fixtures.tsv
            """;

    private Main() {}

    public static void main(String[] args) {
        int exitCode = run(args, System.out, System.err);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length == 0 || (args.length == 1 && "--help".equals(args[0]))) {
            out.print(USAGE);
            return 0;
        }

        try {
            switch (args[0]) {
                case "search" -> search(readOptions(args, Set.of("mode", "query", "topK", "ranking",
                        "explain-score")), out, err);
                case "import" -> importDocuments(readOptions(args, Set.of("file")), out);
                case "gui" -> {
                    readOptions(args, Set.of());
                    SearchWindow.open();
                }
                default -> throw new IllegalArgumentException("Unknown command. Use --help for usage.");
            }
            return 0;
        } catch (IllegalArgumentException failure) {
            err.println(failure.getMessage());
            return 2;
        } catch (IOException failure) {
            err.println("Cannot read the fixture file. Check the path, permissions, and UTF-8 encoding.");
            return 1;
        } catch (SQLException failure) {
            return databaseError(failure.getSQLState(), err);
        } catch (SearchException failure) {
            return databaseError(failure.sqlState(), err);
        }
    }

    private static void search(Map<String, String> options, PrintStream out, PrintStream err) throws SQLException {
        String mode = options.getOrDefault("mode", "naive");
        if (!Set.of("naive", "custom").contains(mode)) {
            throw new IllegalArgumentException("Use --mode=naive or --mode=custom.");
        }
        String ranking = options.getOrDefault("ranking", "bm25");
        boolean explain = options.containsKey("explain-score");
        if (!Set.of("bm25", "id").contains(ranking)) {
            throw new IllegalArgumentException("Use --ranking=bm25 or --ranking=id.");
        }
        if ("naive".equals(mode) && (explain || options.containsKey("ranking"))) {
            throw new IllegalArgumentException("Ranking options require --mode=custom.");
        }
        if (explain && !"bm25".equals(ranking)) {
            throw new IllegalArgumentException("--explain-score requires BM25 ranking.");
        }
        var terms = QueryParser.parseAnd(required(options, "query"));
        int topK;
        try {
            topK = Integer.parseInt(options.getOrDefault("topK", "10"));
        } catch (NumberFormatException failure) {
            throw new IllegalArgumentException("topK must be an integer from 1 to 100.");
        }
        QueryParser.validateTopK(topK);

        var searchMode = "naive".equals(mode) ? SearchRunner.Mode.SQL
                : ("bm25".equals(ranking) ? SearchRunner.Mode.BM25 : SearchRunner.Mode.INDEX);
        try (var connection = DbConfig.fromEnvironment().connect()) {
            var result = SearchRunner.run(connection, searchMode, terms, topK, false, explain);
            if (result.hits().isEmpty()) {
                out.println("No matches.");
            }
            for (var hit : result.hits()) {
                String row = Long.toString(hit.docId());
                if (searchMode != SearchRunner.Mode.SQL) {
                    row += "\t" + result.titles().get(hit.docId());
                }
                if (searchMode == SearchRunner.Mode.BM25) {
                    row += String.format(Locale.ROOT, "\t%.6f", hit.score());
                }
                out.println(row);
                for (var term : result.explanations().getOrDefault(hit.docId(), List.of())) {
                    err.printf(Locale.ROOT, "doc=%d term=%s tf=%d df=%d contribution=%.6f%n",
                            hit.docId(), term.term(), term.termFrequency(), term.documentFrequency(), term.score());
                }
            }
        }
    }

    private static void importDocuments(Map<String, String> options, PrintStream out)
            throws IOException, SQLException {
        var documents = FixtureReader.read(Path.of(required(options, "file")));
        try (var connection = DbConfig.fromEnvironment().connect()) {
            connection.setAutoCommit(false);
            try {
                new DocumentRepository(connection).insertAll(documents);
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
        out.println("Imported " + documents.size() + " documents.");
    }

    private static Map<String, String> readOptions(String[] args, Set<String> allowed) {
        Map<String, String> options = new HashMap<>();
        for (int index = 1; index < args.length; index++) {
            String argument = args[index];
            if ("--explain-score".equals(argument) && allowed.contains("explain-score")) {
                if (options.putIfAbsent("explain-score", "") != null) {
                    throw new IllegalArgumentException("Unexpected or duplicate option. Use --help for usage.");
                }
                continue;
            }
            int separator = argument.indexOf('=');
            if (!argument.startsWith("--") || separator <= 2) {
                throw new IllegalArgumentException("Options must use --name=value syntax.");
            }
            String name = argument.substring(2, separator);
            if ("explain-score".equals(name) || !allowed.contains(name)
                    || options.putIfAbsent(name, argument.substring(separator + 1)) != null) {
                throw new IllegalArgumentException("Unexpected or duplicate option. Use --help for usage.");
            }
        }
        return options;
    }

    private static String required(Map<String, String> options, String name) {
        if (!options.containsKey(name)) {
            throw new IllegalArgumentException("Missing --" + name + " option.");
        }
        return options.get(name);
    }

    private static int databaseError(String state, PrintStream err) {
        err.println(databaseErrorMessage(state));
        return 1;
    }

    static String databaseErrorMessage(String state) {
        // JDBC exception messages can include connection details and bound values.
        return switch (state == null ? "" : state) {
            case "28P01", "28000" -> "PostgreSQL authentication failed. Check DB_USER and DB_PASSWORD.";
            case "3D000" -> "PostgreSQL database does not exist. Check DB_URL and create the database.";
            case "42P01" -> "The documents table is missing. Apply sql/schema_v0.1.sql.";
            case "08001", "08004", "08006" -> "Cannot connect to PostgreSQL. Check DB_URL and server availability.";
            default -> "PostgreSQL operation failed.";
        };
    }
}
