package searchdb;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainTest {
    @ParameterizedTest
    @ValueSource(strings = {"0", "101", "abc"})
    void rejectsInvalidTopKBeforeAccessingDatabase(String topK) {
        assertInvalid("1 to 100", "search", "--mode=naive", "--query=database index", "--topK=" + topK);
    }

    @Test
    void rejectsAnEmptyQueryBeforeAccessingDatabase() {
        assertInvalid("at least one", "search", "--query=");
    }

    @Test
    void rejectsUnknownModeAndDuplicateOptions() {
        assertInvalid("--mode=naive", "search", "--mode=unknown", "--query=database");
        assertInvalid("duplicate", "search", "--query=index", "--query=database");
    }

    @Test
    void rejectsRankingFlagsOutsideRankedMode() {
        assertInvalid("--mode=custom", "search", "--mode=naive", "--query=index", "--explain-score");
        assertInvalid("requires BM25", "search", "--mode=custom", "--ranking=id", "--query=index",
                "--explain-score");
        assertInvalid("--ranking=bm25", "search", "--mode=custom", "--ranking=unknown", "--query=index");
    }

    private static void assertInvalid(String message, String... args) {
        var stdout = new ByteArrayOutputStream();
        var stderr = new ByteArrayOutputStream();
        int result = Main.run(args, new PrintStream(stdout), new PrintStream(stderr));
        assertEquals(2, result);
        assertEquals(0, stdout.size());
        assertTrue(stderr.toString(StandardCharsets.UTF_8).contains(message));
    }
}
