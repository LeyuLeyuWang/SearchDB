package searchdb.rank;

import searchdb.index.InvertedIndex;

public final class CorpusStats {
    private final InvertedIndex index;
    private final double averageDocumentLength;

    public CorpusStats(InvertedIndex index) {
        this.index = index;
        this.averageDocumentLength = index.docCount() == 0
                ? 0.0 : (double) index.totalDocumentLength() / index.docCount();
    }

    public double averageDocumentLength() {
        return averageDocumentLength;
    }

    public int documentCount() {
        return index.docCount();
    }

    public int documentFrequency(String term) {
        return index.documentFrequency(term);
    }

    public int documentLength(long docId) {
        return index.docLength(docId);
    }

    public int termFrequency(String term, long docId) {
        return index.termFrequency(term, docId);
    }
}
