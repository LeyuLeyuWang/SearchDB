package searchdb.tokenize;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class Tokenizer {
    private static final Pattern TOKEN = Pattern.compile("[a-z0-9]+");

    private Tokenizer() {}

    public static List<String> tokenize(String text) {
        var matcher = TOKEN.matcher(text.toLowerCase(Locale.ROOT));
        List<String> tokens = new ArrayList<>();
        while (matcher.find()) {
            tokens.add(matcher.group());
        }
        return tokens;
    }

    public static boolean isToken(String value) {
        return value != null && TOKEN.matcher(value).matches();
    }

    public static NormalizedDocument normalizeDocument(String title, String content) {
        List<String> tokens = tokenize(title);
        tokens.addAll(tokenize(content));
        String text = tokens.isEmpty() ? " " : " " + String.join(" ", tokens) + " ";
        return new NormalizedDocument(text, tokens.size());
    }

    public record NormalizedDocument(String text, int length) {}
}
