package searchdb.tokenize;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class QueryParser {
    private static final int MAX_TERMS = 8;

    private QueryParser() {}

    public static List<String> parseAnd(String query) {
        return validateAndTerms(Tokenizer.tokenize(query));
    }

    public static List<String> validateAndTerms(List<String> terms) {
        if (terms == null || terms.isEmpty()) {
            throw new IllegalArgumentException("Query must contain at least one English letter or digit.");
        }
        Set<String> uniqueTerms = new LinkedHashSet<>();
        for (String term : terms) {
            if (!Tokenizer.isToken(term)) {
                throw new IllegalArgumentException("Search terms must be normalized [a-z0-9]+ tokens.");
            }
            uniqueTerms.add(term);
            if (uniqueTerms.size() > MAX_TERMS) {
                throw new IllegalArgumentException("Query may contain at most 8 distinct terms.");
            }
        }
        return List.copyOf(uniqueTerms);
    }

    public static void validateTopK(int topK) {
        if (topK < 1 || topK > 100) {
            throw new IllegalArgumentException("topK must be an integer from 1 to 100.");
        }
    }
}
