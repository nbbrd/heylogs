package internal.heylogs;

import com.vladsch.flexmark.ext.yaml.front.matter.YamlFrontMatterBlock;
import com.vladsch.flexmark.util.ast.Document;
import com.vladsch.flexmark.util.ast.Node;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import lombok.NonNull;
import nbbrd.design.VisibleForTesting;
import nbbrd.heylogs.Config;
import org.jspecify.annotations.Nullable;

/**
 * Loads heylogs configuration from the {@code heylogs} entry of a changelog YAML front matter.
 * <p>
 * Only a small subset of YAML is supported: a mapping of scalars under the {@code heylogs} key,
 * where lists ({@code rules}, {@code domains}) can be written as comma-separated values,
 * flow sequences ({@code [a, b]}) or block sequences ({@code - a}).
 * Other entries of the front matter are ignored.
 */
public final class ConfigFrontMatter {

    private ConfigFrontMatter() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }

    /**
     * The front matter key under which heylogs configuration is defined.
     */
    public static final String ROOT_KEY = "heylogs";

    public static @NonNull Config fromDocument(@NonNull Document document) {
        Node first = document.getFirstChild();
        return first instanceof YamlFrontMatterBlock ? fromYaml(first.getChars().toString()) : Config.DEFAULT;
    }

    @VisibleForTesting
    static @NonNull Config fromYaml(@NonNull String yaml) {
        return ConfigProperties.fromProperties(toProperties(yaml));
    }

    @VisibleForTesting
    static @NonNull Properties toProperties(@NonNull String yaml) {
        Properties result = new Properties();
        String[] lines = yaml.split("\r?\n", -1);

        int index = indexOfRoot(lines);
        if (index == -1) {
            return result;
        }

        int childIndent = -1;
        String listKey = null;
        List<String> listItems = new ArrayList<>();

        for (index++; index < lines.length; index++) {
            String line = stripComment(lines[index]);
            if (line.trim().isEmpty()) {
                continue;
            }
            if (line.charAt(0) == '\t') {
                throw invalid(index, "tabs are not allowed for indentation");
            }
            int indent = indentOf(line);
            if (indent == 0) {
                break;
            }
            String content = line.trim();
            if (childIndent == -1) {
                childIndent = indent;
            }
            if (indent >= childIndent && (content.equals("-") || content.startsWith("- "))) {
                if (listKey == null) {
                    throw invalid(index, "unexpected list item");
                }
                addIfNotEmpty(listItems, unquote(content.substring(1).trim()));
            } else if (indent == childIndent) {
                putList(result, listKey, listItems);
                listKey = null;
                Entry entry = parseEntry(content);
                if (entry == null) {
                    throw invalid(index, "expected 'key: value'");
                }
                if (entry.getValue().isEmpty()) {
                    listKey = entry.getKey();
                } else {
                    String value = parseValue(entry.getValue());
                    if (!value.isEmpty()) {
                        result.setProperty(entry.getKey(), value);
                    }
                }
            } else {
                throw invalid(index, "unexpected indentation");
            }
        }
        putList(result, listKey, listItems);

        return result;
    }

    private static int indexOfRoot(String[] lines) {
        for (int i = 0; i < lines.length; i++) {
            if (indentOf(lines[i]) == 0) {
                Entry entry = parseEntry(stripComment(lines[i]).trim());
                if (entry != null && entry.getKey().equals(ROOT_KEY)) {
                    if (!entry.getValue().isEmpty()) {
                        throw invalid(i, "expected an indented block under '" + ROOT_KEY + "'");
                    }
                    return i;
                }
            }
        }
        return -1;
    }

    /**
     * Parses a trimmed {@code key: value} line without regex to avoid catastrophic backtracking.
     */
    private static @Nullable Entry parseEntry(String content) {
        int colon = content.indexOf(':');
        if (colon <= 0 || "#'\"[]{},-".indexOf(content.charAt(0)) != -1) {
            return null;
        }
        for (int i = 0; i < colon; i++) {
            if (Character.isWhitespace(content.charAt(i))) {
                return null;
            }
        }
        if (colon + 1 < content.length() && !Character.isWhitespace(content.charAt(colon + 1))) {
            return null;
        }
        return new Entry(
                content.substring(0, colon), content.substring(colon + 1).trim());
    }

    @lombok.Value
    private static class Entry {
        String key;
        String value;
    }

    private static void addIfNotEmpty(List<String> list, String item) {
        if (!item.isEmpty()) {
            list.add(item);
        }
    }

    private static void putList(Properties properties, @Nullable String key, List<String> items) {
        if (key != null && !items.isEmpty()) {
            properties.setProperty(key, String.join(",", items));
        }
        items.clear();
    }

    private static String parseValue(String value) {
        if (value.startsWith("[") && value.endsWith("]")) {
            List<String> items = new ArrayList<>();
            for (String item : value.substring(1, value.length() - 1).split(",", -1)) {
                addIfNotEmpty(items, unquote(item.trim()));
            }
            return String.join(",", items);
        }
        return unquote(value);
    }

    private static String unquote(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if (first == '"' && last == '"') {
                return value.substring(1, value.length() - 1);
            }
            if (first == '\'' && last == '\'') {
                return value.substring(1, value.length() - 1).replace("''", "'");
            }
        }
        return value;
    }

    private static String stripComment(String line) {
        char quote = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                }
            } else if ((c == '"' || c == '\'') && (i == 0 || isQuoteStart(line.charAt(i - 1)))) {
                quote = c;
            } else if (c == '#' && (i == 0 || Character.isWhitespace(line.charAt(i - 1)))) {
                return stripTrailingWhitespace(line.substring(0, i));
            }
        }
        return stripTrailingWhitespace(line);
    }

    private static String stripTrailingWhitespace(String text) {
        int end = text.length();
        while (end > 0 && Character.isWhitespace(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(0, end);
    }

    private static boolean isQuoteStart(char previous) {
        return Character.isWhitespace(previous) || previous == '[' || previous == ',';
    }

    private static int indentOf(String line) {
        int result = 0;
        while (result < line.length() && line.charAt(result) == ' ') {
            result++;
        }
        return result;
    }

    private static IllegalArgumentException invalid(int lineIndex, String message) {
        return new IllegalArgumentException(
                "Invalid '" + ROOT_KEY + "' front matter at line " + (lineIndex + 1) + ": " + message);
    }
}
