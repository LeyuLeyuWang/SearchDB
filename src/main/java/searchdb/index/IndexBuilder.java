package searchdb.index;

import searchdb.model.Document;
import searchdb.model.Posting;
import searchdb.tokenize.Tokenizer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class IndexBuilder {
    public InvertedIndex build(List<Document> documents) {
        Map<String, List<Posting>> postingsByTerm = new HashMap<>();
        Map<Long, Integer> docLengths = new HashMap<>();
        for (Document document : documents) {
            var titleTokens = Tokenizer.tokenize(document.title());
            var contentTokens = Tokenizer.tokenize(document.content());
            int length = titleTokens.size() + contentTokens.size();
            if (docLengths.putIfAbsent(document.id(), length) != null) {
                throw new IllegalArgumentException("Duplicate document ID: " + document.id());
            }

            Map<String, Integer> frequencies = new HashMap<>();
            for (String token : titleTokens) {
                frequencies.merge(token, 1, Integer::sum);
            }
            for (String token : contentTokens) {
                frequencies.merge(token, 1, Integer::sum);
            }
            frequencies.forEach((term, frequency) ->
                    postingsByTerm.computeIfAbsent(term, ignored -> new ArrayList<>())
                            .add(new Posting(document.id(), frequency, List.of())));
        }
        postingsByTerm.replaceAll((term, postings) -> {
            postings.sort(Comparator.comparingLong(Posting::docId));
            return List.copyOf(postings);
        });
        return new InvertedIndex(postingsByTerm, docLengths);
    }
}
