package searchdb;

import org.junit.jupiter.api.Test;
import searchdb.tokenize.Tokenizer;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TokenizerTest {
    @Test
    void appliesRootLocaleAndAsciiTokens() {
        Locale previous = Locale.getDefault();
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        try {
            assertEquals(List.of("index", "x2", "caf", "x2"), Tokenizer.tokenize("INDEX-x2, café X2 中文"));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void keepsDuplicatesAndSeparatesFields() {
        var normalized = Tokenizer.normalizeDocument("Data", "BASE CO2 co2");
        assertEquals(" data base co2 co2 ", normalized.text());
        assertEquals(4, normalized.length());
    }

    @Test
    void usesOneSpaceForNoTokens() {
        assertEquals(new Tokenizer.NormalizedDocument(" ", 0), Tokenizer.normalizeDocument("", "..."));
    }
}
