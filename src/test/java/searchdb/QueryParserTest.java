package searchdb;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import searchdb.tokenize.QueryParser;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QueryParserTest {
    @Test
    void preservesFirstOccurrenceOfEachNormalizedTerm() {
        assertEquals(List.of("database", "index"), QueryParser.parseAnd("DATAbase - index Database"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "%_?!", "中文"})
    void rejectsQueriesWithoutTokens(String query) {
        assertThrows(IllegalArgumentException.class, () -> QueryParser.parseAnd(query));
    }

    @Test
    void limitsDistinctTermsAfterDeduplication() {
        assertEquals(8, QueryParser.parseAnd("a b c d e f g h a").size());
        assertThrows(IllegalArgumentException.class, () -> QueryParser.parseAnd("a b c d e f g h i"));
    }

    @Test
    void rejectsPatternMetacharactersInDirectTokenInput() {
        assertThrows(IllegalArgumentException.class, () -> QueryParser.validateAndTerms(List.of("data%")));
        assertThrows(IllegalArgumentException.class, () -> QueryParser.validateAndTerms(List.of("_")));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 101})
    void rejectsTopKOutsideTheRange(int topK) {
        assertThrows(IllegalArgumentException.class, () -> QueryParser.validateTopK(topK));
    }

    @Test
    void acceptsTopKBoundaries() {
        assertDoesNotThrow(() -> QueryParser.validateTopK(1));
        assertDoesNotThrow(() -> QueryParser.validateTopK(100));
    }
}
