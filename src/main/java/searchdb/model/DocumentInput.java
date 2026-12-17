package searchdb.model;

import java.util.Objects;

public record DocumentInput(String title, String content) {
    public DocumentInput {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(content, "content");
    }
}
