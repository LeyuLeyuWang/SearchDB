package searchdb.search;

import searchdb.model.SearchHit;

import java.util.List;

public interface SearchEngine {
    /** Searches for all normalized tokens and returns up to topK hits. */
    List<SearchHit> searchAnd(List<String> terms, int topK);
}
