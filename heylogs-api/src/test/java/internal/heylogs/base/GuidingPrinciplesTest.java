package internal.heylogs.base;

import static internal.heylogs.base.GuidingPrinciples.validateForHumans;
import static internal.heylogs.base.GuidingPrinciples.validateLatestVersionFirst;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Index.atIndex;
import static tests.heylogs.api.Sample.asHeading;
import static tests.heylogs.api.Sample.using;
import static tests.heylogs.spi.RuleAssert.assertRuleCompliance;

import com.vladsch.flexmark.ast.Heading;
import com.vladsch.flexmark.util.ast.Node;
import java.util.Objects;
import nbbrd.heylogs.Nodes;
import nbbrd.heylogs.spi.RuleContext;
import nbbrd.heylogs.spi.RuleIssue;
import org.junit.jupiter.api.Test;

public class GuidingPrinciplesTest {

    @Test
    public void testCompliance() {
        assertRuleCompliance(new GuidingPrinciples.Batch());
    }

    @Test
    public void testSample() {
        Node sample = using("/Main.md");
        for (GuidingPrinciples rule : GuidingPrinciples.values()) {
            assertThat(Nodes.of(Node.class)
                            .descendants(sample)
                            .map(node -> rule.getRuleIssueOrNull(node, RuleContext.DEFAULT))
                            .filter(Objects::nonNull))
                    .isEmpty();
        }
    }

    @Test
    public void testValidateForHumans() {
        assertThat(validateForHumans(using("/Main.md"))).isNull();

        assertThat(validateForHumans(using("/Empty.md")))
                .isEqualTo(RuleIssue.builder()
                        .message("Missing Changelog heading")
                        .line(1)
                        .column(1)
                        .build());

        assertThat(validateForHumans(using("/NoChangelog.md")))
                .isEqualTo(RuleIssue.builder()
                        .message("Invalid Changelog heading: Invalid text: expecting 'Changelog', found 'Stuff'")
                        .line(1)
                        .column(1)
                        .build());

        assertThat(validateForHumans(using("/TooManyChangelog.md")))
                .isEqualTo(RuleIssue.builder()
                        .message("Too many Changelog headings")
                        .line(1)
                        .column(1)
                        .build());
    }

    @Test
    public void testValidateEntryForEveryVersions() {
        assertThat(Nodes.of(Heading.class).descendants(using("/Main.md")))
                .map(GuidingPrinciples::validateAllH2ContainAVersion)
                .isNotEmpty()
                .filteredOn(Objects::nonNull)
                .isEmpty();

        assertThat(Nodes.of(Heading.class).descendants(using("/InvalidVersion.md")))
                .map(GuidingPrinciples::validateAllH2ContainAVersion)
                .isNotEmpty()
                .filteredOn(Objects::nonNull)
                .contains(
                        RuleIssue.builder()
                                .message("Invalid version heading: Invalid date format")
                                .line(4)
                                .column(1)
                                .build(),
                        atIndex(0))
                .contains(
                        RuleIssue.builder()
                                .message("Invalid version heading: Missing date part")
                                .line(5)
                                .column(1)
                                .build(),
                        atIndex(1))
                .contains(
                        RuleIssue.builder()
                                .message("Invalid version heading: Missing ref link")
                                .line(6)
                                .column(1)
                                .build(),
                        atIndex(2))
                .hasSize(3);
    }

    @Test
    public void testValidateTypeOfChangesGrouped() {
        assertThat(Nodes.of(Heading.class).descendants(using("/Main.md")))
                .map(GuidingPrinciples::validateTypeOfChangesGrouped)
                .isNotEmpty()
                .filteredOn(Objects::nonNull)
                .isEmpty();

        assertThat(Nodes.of(Heading.class).descendants(using("/InvalidTypeOfChange.md")))
                .map(GuidingPrinciples::validateTypeOfChangesGrouped)
                .isNotEmpty()
                .filteredOn(Objects::nonNull)
                .contains(
                        RuleIssue.builder()
                                .message("Invalid type-of-change heading: Cannot parse 'Stuff'")
                                .line(7)
                                .column(1)
                                .build(),
                        atIndex(0))
                .hasSize(1);
    }

    @Test
    public void testValidateLinkable() {
        assertThat(Nodes.of(Heading.class).descendants(using("/Main.md")))
                .map(GuidingPrinciples::validateLinkable)
                .isNotEmpty()
                .filteredOn(Objects::nonNull)
                .isEmpty();

        assertThat(Nodes.of(Heading.class).descendants(using("/MissingReference.md")))
                .map(GuidingPrinciples::validateLinkable)
                .isNotEmpty()
                .filteredOn(Objects::nonNull)
                .contains(
                        RuleIssue.builder()
                                .message("Missing reference '1.1.0'")
                                .line(5)
                                .column(1)
                                .build(),
                        atIndex(0))
                .hasSize(1);

        assertThat(Nodes.of(Heading.class).descendants(using("/DirectLink.md")))
                .map(GuidingPrinciples::validateLinkable)
                .isNotEmpty()
                .filteredOn(Objects::nonNull)
                .isEmpty();
    }

    @Test
    public void testValidateDateDisplayed() {
        assertThat(GuidingPrinciples.validateDateDisplayed(asHeading("## [2026-12-04]")))
                .isNull();

        assertThat(Nodes.of(Heading.class).descendants(using("/Main.md")))
                .map(GuidingPrinciples::validateDateDisplayed)
                .isNotEmpty()
                .filteredOn(Objects::nonNull)
                .isEmpty();

        assertThat(Nodes.of(Heading.class).descendants(using("/MissingDate.md")))
                .map(GuidingPrinciples::validateDateDisplayed)
                .isNotEmpty()
                .filteredOn(Objects::nonNull)
                .contains(
                        RuleIssue.builder()
                                .message("Missing date for version '1.0.0'")
                                .line(4)
                                .column(1)
                                .build(),
                        atIndex(0))
                .hasSize(1);
    }

    @Test
    public void testValidateLatestVersionFirst() {
        assertThat(validateLatestVersionFirst(using("/Main.md"))).isNull();

        assertThat(validateLatestVersionFirst(using("/Empty.md"))).isNull();

        assertThat(validateLatestVersionFirst(using("/NotLatestVersionFirst.md")))
                .isEqualTo(RuleIssue.builder()
                        .message("Version 'Unreleased' should come before '1.1.0' (2019-02-15)")
                        .line(3)
                        .column(1)
                        .build());

        assertThat(validateLatestVersionFirst(using("/UnsortedVersion.md")))
                .isEqualTo(RuleIssue.builder()
                        .message("Version '1.1.0' (2019-02-15) should come before '1.0.0' (2017-06-20)")
                        .line(3)
                        .column(1)
                        .build());

        assertThat(validateLatestVersionFirst(using("/InvalidVersion.md")))
                .isNotNull()
                .satisfies(issue -> {
                    assertThat(issue.getLine()).isEqualTo(7);
                    assertThat(issue.getColumn()).isEqualTo(1);
                    assertThat(issue.getMessage()).contains("should come before");
                });
    }
}
