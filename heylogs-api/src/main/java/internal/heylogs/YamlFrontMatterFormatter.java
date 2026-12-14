package internal.heylogs;

import com.vladsch.flexmark.ext.yaml.front.matter.YamlFrontMatterBlock;
import com.vladsch.flexmark.formatter.*;
import com.vladsch.flexmark.util.ast.Document;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.DataHolder;
import java.util.Collections;
import java.util.Set;
import lombok.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Renders YAML front matter like flexmark's own formatter but with normalized line endings,
 * so that a CRLF front matter does not end up mixed with the LF output of the rest of the document.
 */
final class YamlFrontMatterFormatter implements PhasedNodeFormatter {

    @Override
    public Set<FormattingPhase> getFormattingPhases() {
        return Collections.singleton(FormattingPhase.DOCUMENT_FIRST);
    }

    @Override
    public @Nullable Set<Class<?>> getNodeClasses() {
        return null;
    }

    @Override
    public void renderDocument(
            @NonNull NodeFormatterContext context,
            @NonNull MarkdownWriter markdown,
            @NonNull Document document,
            @NonNull FormattingPhase phase) {
        Node node = document.getFirstChild();
        if (phase == FormattingPhase.DOCUMENT_FIRST && node instanceof YamlFrontMatterBlock) {
            markdown.openPreFormatted(false);
            markdown.append(node.getChars().toString().replace("\r\n", "\n")).blankLine();
            markdown.closePreFormatted();
        }
    }

    @Override
    public Set<NodeFormattingHandler<?>> getNodeFormattingHandlers() {
        return Collections.singleton(
                new NodeFormattingHandler<>(YamlFrontMatterBlock.class, (node, context, markdown) -> {
                    // already rendered in DOCUMENT_FIRST phase
                }));
    }

    static final class Factory implements NodeFormatterFactory {

        @Override
        public @NonNull NodeFormatter create(@NonNull DataHolder options) {
            return new YamlFrontMatterFormatter();
        }
    }
}
