package searchdb.index;

import searchdb.model.Posting;

import java.util.ArrayList;
import java.util.List;

public final class Intersections {
    private Intersections() {}

    /** Returns entries from left whose document IDs occur in both ascending lists. */
    public static List<Posting> mergeAnd(List<Posting> left, List<Posting> right) {
        List<Posting> matches = new ArrayList<>();
        int i = 0;
        int j = 0;
        while (i < left.size() && j < right.size()) {
            Posting lhs = left.get(i);
            Posting rhs = right.get(j);
            int order = Long.compare(lhs.docId(), rhs.docId());
            if (order == 0) {
                matches.add(lhs);
                i++;
                j++;
            } else if (order < 0) {
                i++;
            } else {
                j++;
            }
        }
        return matches;
    }
}
