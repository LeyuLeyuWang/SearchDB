package searchdb.db;

import searchdb.model.DocumentInput;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class FixtureReader {
    private FixtureReader() {}

    public static List<DocumentInput> read(Path path) throws IOException {
        try (var reader = Files.newBufferedReader(path)) {
            String header = reader.readLine();
            if (!"title\tcontent".equals(header) && !"\uFEFFtitle\tcontent".equals(header)) {
                throw new IllegalArgumentException("TSV header must contain title and content separated by a tab.");
            }

            List<DocumentInput> documents = new ArrayList<>();
            int lineNumber = 1;
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                int separator = line.indexOf('\t');
                if (separator < 0 || separator != line.lastIndexOf('\t')) {
                    throw new IllegalArgumentException("TSV line " + lineNumber + " must contain exactly two columns.");
                }
                documents.add(new DocumentInput(line.substring(0, separator), line.substring(separator + 1)));
            }
            if (documents.isEmpty()) {
                throw new IllegalArgumentException("TSV must contain at least one document.");
            }
            return documents;
        }
    }
}
