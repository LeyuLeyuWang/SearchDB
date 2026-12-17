package searchdb;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import searchdb.db.FixtureReader;
import searchdb.model.DocumentInput;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FixtureReaderTest {
    @TempDir
    Path temp;

    @Test
    void readsDemoCorpusAndPreservesEmptyContent() throws IOException {
        var documents = FixtureReader.read(Path.of("data", "fixtures.tsv"));
        assertEquals(20, documents.size());
        assertEquals(new DocumentInput("Empty Body", ""), documents.get(9));
    }

    @Test
    void rejectsMalformedRowsWithTheirLineNumber() throws IOException {
        Path file = Files.writeString(temp.resolve("broken.tsv"), "title\tcontent\nA\tB\nnot tabular\n");
        var error = assertThrows(IllegalArgumentException.class, () -> FixtureReader.read(file));
        assertTrue(error.getMessage().contains("line 3"));
    }
}
