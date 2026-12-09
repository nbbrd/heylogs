package internal.heylogs.base;

import static nbbrd.heylogs.Util.illegalArgumentToNull;
import static nbbrd.heylogs.spi.RuleSupport.nameToId;

import com.vladsch.flexmark.ast.Heading;
import com.vladsch.flexmark.ast.Link;
import com.vladsch.flexmark.ast.LinkRef;
import com.vladsch.flexmark.ast.Reference;
import com.vladsch.flexmark.ast.util.ReferenceRepository;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Document;
import com.vladsch.flexmark.util.ast.Node;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.NonNull;
import nbbrd.design.DirectImpl;
import nbbrd.design.MightBeGenerated;
import nbbrd.design.VisibleForTesting;
import nbbrd.heylogs.Changelog;
import nbbrd.heylogs.Nodes;
import nbbrd.heylogs.TypeOfChange;
import nbbrd.heylogs.Version;
import nbbrd.heylogs.spi.*;
import nbbrd.service.ServiceProvider;

public enum GuidingPrinciples implements Rule {
    FOR_HUMANS {
        @Override
        public RuleIssue getRuleIssueOrNull(@NonNull Node node, @NonNull RuleContext context) {
            return node instanceof Document ? validateForHumans((Document) node) : NO_RULE_ISSUE;
        }

        @Override
        public @NonNull String getRuleName() {
            return "For humans";
        }
    },
    ALL_H2_CONTAIN_A_VERSION {
        @Override
        public RuleIssue getRuleIssueOrNull(@NonNull Node node, @NonNull RuleContext context) {
            return node instanceof Heading ? validateAllH2ContainAVersion((Heading) node) : NO_RULE_ISSUE;
        }

        @Override
        public @NonNull String getRuleName() {
            return "All H2 contain a version";
        }
    },
    TYPE_OF_CHANGES_GROUPED {
        @Override
        public RuleIssue getRuleIssueOrNull(@NonNull Node node, @NonNull RuleContext context) {
            return node instanceof Heading ? validateTypeOfChangesGrouped((Heading) node) : NO_RULE_ISSUE;
        }

        @Override
        public @NonNull String getRuleName() {
            return "Type of changes grouped";
        }
    },
    LINKABLE {
        @Override
        public RuleIssue getRuleIssueOrNull(@NonNull Node node, @NonNull RuleContext context) {
            return node instanceof Heading ? validateLinkable((Heading) node) : NO_RULE_ISSUE;
        }

        @Override
        public @NonNull String getRuleName() {
            return "Linkable";
        }
    },
    LATEST_VERSION_FIRST {
        @Override
        public RuleIssue getRuleIssueOrNull(@NonNull Node node, @NonNull RuleContext context) {
            return node instanceof Document ? validateLatestVersionFirst((Document) node) : NO_RULE_ISSUE;
        }

        @Override
        public @NonNull String getRuleName() {
            return "Latest version first";
        }
    },
    DATE_DISPLAYED {
        @Override
        public RuleIssue getRuleIssueOrNull(@NonNull Node node, @NonNull RuleContext context) {
            return node instanceof Heading ? validateDateDisplayed((Heading) node) : NO_RULE_ISSUE;
        }

        @Override
        public @NonNull String getRuleName() {
            return "Date displayed";
        }
    };

    @Override
    public @NonNull String getRuleId() {
        return nameToId(this);
    }

    @Override
    public @NonNull String getRuleModuleId() {
        return "api";
    }

    @Override
    public boolean isRuleAvailable() {
        return true;
    }

    @Override
    public @NonNull RuleSeverity getRuleSeverity() {
        return RuleSeverity.ERROR;
    }

    @VisibleForTesting
    static RuleIssue validateForHumans(@NonNull Document document) {
        List<Heading> headings = Nodes.of(Heading.class)
                .descendants(document)
                .filter(Changelog::isChangelogLevel)
                .collect(Collectors.toList());

        switch (headings.size()) {
            case 0:
                return RuleIssue.builder()
                        .message("Missing Changelog heading")
                        .location(document)
                        .build();
            case 1:
                try {
                    Changelog.parse(headings.get(0));
                    return NO_RULE_ISSUE;
                } catch (IllegalArgumentException ex) {
                    return RuleIssue.builder()
                            .message("Invalid Changelog heading: " + ex.getMessage())
                            .location(headings.get(0))
                            .build();
                }
            default:
                return RuleIssue.builder()
                        .message("Too many Changelog headings")
                        .location(document)
                        .build();
        }
    }

    @VisibleForTesting
    static RuleIssue validateAllH2ContainAVersion(@NonNull Heading heading) {
        if (!Version.isVersionLevel(heading)) {
            return NO_RULE_ISSUE;
        }
        try {
            Version.parse(heading);
        } catch (IllegalArgumentException ex) {
            return RuleIssue.builder()
                    .message("Invalid version heading: " + ex.getMessage())
                    .location(heading)
                    .build();
        }
        return NO_RULE_ISSUE;
    }

    @VisibleForTesting
    static RuleIssue validateTypeOfChangesGrouped(@NonNull Heading heading) {
        if (!TypeOfChange.isTypeOfChangeLevel(heading)) {
            return NO_RULE_ISSUE;
        }
        try {
            TypeOfChange.parse(heading);
        } catch (IllegalArgumentException ex) {
            return RuleIssue.builder()
                    .message("Invalid type-of-change heading: " + ex.getMessage())
                    .location(heading)
                    .build();
        }
        return NO_RULE_ISSUE;
    }

    @VisibleForTesting
    static RuleIssue validateLinkable(@NonNull Heading heading) {
        if (!Version.isVersionLevel(heading)) {
            return NO_RULE_ISSUE;
        }

        Version version = illegalArgumentToNull(Version::parse).apply(heading);

        if (version != null && version.getLink() == null) {
            ReferenceRepository repository = Parser.REFERENCES.get(heading.getDocument());
            String normalizeRef = repository.normalizeKey(version.getRef());
            Reference reference = repository.get(normalizeRef);

            return reference == null
                    ? RuleIssue.builder()
                            .message("Missing reference '" + version.getRef() + "'")
                            .location(heading)
                            .build()
                    : NO_RULE_ISSUE;
        }
        return NO_RULE_ISSUE;
    }

    @VisibleForTesting
    static RuleIssue validateLatestVersionFirst(@NonNull Document doc) {
        List<VersionNode> versions = VersionNode.allOf(doc);

        Comparator<VersionNode> comparator = Comparator.comparing(
                        (VersionNode item) -> item.getVersion().getDate())
                .reversed();
        if (versions.size() > 1) {
            Iterator<VersionNode> iterator = versions.iterator();
            VersionNode previous = iterator.next();
            while (iterator.hasNext()) {
                VersionNode current = iterator.next();
                if (comparator.compare(previous, current) > 0) {
                    return RuleIssue.builder()
                            .message("Version " + versionLabel(current.getVersion()) + " should come before "
                                    + versionLabel(previous.getVersion()))
                            .location(current.getNode())
                            .build();
                }
                previous = current;
            }
        }
        return NO_RULE_ISSUE;
    }

    @VisibleForTesting
    static RuleIssue validateDateDisplayed(@NonNull Heading heading) {
        if (!Version.isVersionLevel(heading)) {
            return NO_RULE_ISSUE;
        }
        Iterator<Node> parts = heading.getChildIterator();
        if (!parts.hasNext()) {
            return NO_RULE_ISSUE; // malformed heading — ALL_H2_CONTAIN_A_VERSION handles this
        }
        Node firstPart = parts.next();
        String ref;
        if (firstPart instanceof LinkRef) {
            ref = ((LinkRef) firstPart).getReference().toString();
        } else if (firstPart instanceof Link) {
            ref = ((Link) firstPart).getText().toString();
        } else {
            return NO_RULE_ISSUE; // malformed heading — ALL_H2_CONTAIN_A_VERSION handles this
        }
        if (ref.equalsIgnoreCase("unreleased")) {
            return NO_RULE_ISSUE; // Unreleased version has no date by design
        }
        if (!parts.hasNext()) {
            try {
                Version.parse(heading);
                return NO_RULE_ISSUE;
            } catch (IllegalArgumentException ex) {
                // A released heading without a parseable date ref still needs an explicit date.
            }
            return RuleIssue.builder()
                    .message("Missing date for version '" + ref + "'")
                    .location(heading)
                    .build();
        }
        return NO_RULE_ISSUE;
    }

    private static String versionLabel(Version version) {
        return version.isReleased()
                ? "'" + version.getRef() + "' (" + version.getDate() + ")"
                : "'" + version.getRef() + "'";
    }

    @lombok.Value
    private static class VersionNode {
        Version version;
        Node node;

        static VersionNode parse(Heading node) {
            return new VersionNode(Version.parse(node), node);
        }

        static List<VersionNode> allOf(Document doc) {
            return Nodes.of(Heading.class)
                    .descendants(doc)
                    .filter(Version::isVersionLevel)
                    .map(illegalArgumentToNull(VersionNode::parse))
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
        }
    }

    @SuppressWarnings("unused")
    @DirectImpl
    @MightBeGenerated
    @ServiceProvider
    public static final class Batch implements RuleBatch {

        @Override
        public @NonNull Stream<Rule> getProviders() {
            return Stream.of(GuidingPrinciples.values());
        }
    }
}
