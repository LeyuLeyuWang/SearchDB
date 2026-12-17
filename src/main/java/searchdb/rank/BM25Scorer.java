package searchdb.rank;

import searchdb.tokenize.QueryParser;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongToDoubleFunction;

public final class BM25Scorer {
    private static final double K1 = 1.2;
    private static final double B = 0.75;
    private final CorpusStats stats;

    public BM25Scorer(CorpusStats stats) {
        this.stats = stats;
    }

    public double score(long docId, List<String> queryTerms) {
        return prepare(queryTerms).applyAsDouble(docId);
    }

    public LongToDoubleFunction prepare(List<String> queryTerms) {
        List<String> terms = orderedTerms(queryTerms);
        if (stats.averageDocumentLength() == 0.0) {
            return docId -> 0.0;
        }
        var weights = terms.stream().map(term -> new WeightedTerm(term, inverseDocumentFrequency(term))).toList();
        return docId -> {
            double score = 0.0;
            double normalization = normalization(docId);
            for (WeightedTerm weight : weights) {
                int frequency = stats.termFrequency(weight.term(), docId);
                score += contribution(frequency, normalization, weight.idf());
            }
            return score;
        };
    }

    public List<TermScore> explain(long docId, List<String> queryTerms) {
        List<String> terms = orderedTerms(queryTerms);
        if (stats.averageDocumentLength() == 0.0) {
            return List.of();
        }
        double normalization = normalization(docId);
        List<TermScore> details = new ArrayList<>();
        for (String term : terms) {
            int frequency = stats.termFrequency(term, docId);
            double score = contribution(frequency, normalization, inverseDocumentFrequency(term));
            details.add(new TermScore(term, frequency, stats.documentFrequency(term), score));
        }
        return List.copyOf(details);
    }

    public double inverseDocumentFrequency(String term) {
        int df = stats.documentFrequency(term);
        return Math.log1p((stats.documentCount() - df + 0.5) / (df + 0.5));
    }

    private double normalization(long docId) {
        return K1 * (1.0 - B + B * stats.documentLength(docId) / stats.averageDocumentLength());
    }

    private static double contribution(int frequency, double normalization, double idf) {
        return idf * frequency * (K1 + 1.0) / (frequency + normalization);
    }

    private static List<String> orderedTerms(List<String> queryTerms) {
        // A fixed addition order makes ranking stable if query words are reordered.
        return QueryParser.validateAndTerms(queryTerms).stream().sorted().toList();
    }

    private record WeightedTerm(String term, double idf) {}

    public record TermScore(String term, int termFrequency, int documentFrequency, double score) {}
}
