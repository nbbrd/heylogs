package nbbrd.heylogs.ext.rules;

import static internal.heylogs.base.BaseVersionings.REGEX_VERSIONING;
import static nbbrd.heylogs.ext.rules.LinkRules.*;
import static nbbrd.heylogs.ext.rules.RulesTestHelper.asBulletListItem;
import static nbbrd.heylogs.ext.rules.RulesTestHelper.asLink;
import static nbbrd.heylogs.spi.ForgeLinkType.ISSUE;
import static org.assertj.core.api.Assertions.assertThat;
import static tests.heylogs.api.Sample.using;
import static tests.heylogs.spi.RuleAssert.assertRuleCompliance;

import com.vladsch.flexmark.ast.BulletListItem;
import com.vladsch.flexmark.ast.LinkNodeBase;
import com.vladsch.flexmark.util.ast.Node;
import internal.heylogs.FlexmarkIO;
import internal.heylogs.base.PrefixTagging;
import java.util.Objects;
import nbbrd.heylogs.Config;
import nbbrd.heylogs.Nodes;
import nbbrd.heylogs.spi.*;
import org.junit.jupiter.api.Test;

public class LinkRulesTest {

    @Test
    public void testCompliance() {
        assertRuleCompliance(new LinkRules.Batch());
    }

    @Test
    public void test() {
        Node sample = using("/Main.md");
        for (LinkRules rule : LinkRules.values()) {
            if (rule.getRuleSeverity() == RuleSeverity.OFF) continue;
            assertThat(Nodes.of(Node.class)
                            .descendants(sample)
                            .map(node -> rule.getRuleIssueOrNull(node, RuleContext.DEFAULT))
                            .filter(Objects::nonNull))
                    .isEmpty();
        }
    }

    @Test
    public void testValidateHttps() {
        assertThat(Nodes.of(LinkNodeBase.class).descendants(using("/Main.md")))
                .map(LinkRules::validateHttps)
                .isNotEmpty()
                .filteredOn(Objects::nonNull)
                .isEmpty();

        assertThat(Nodes.of(LinkNodeBase.class).descendants(using("/NonHttps.md")))
                .map(LinkRules::validateHttps)
                .isNotEmpty()
                .filteredOn(Objects::nonNull)
                .contains(
                        RuleIssue.builder()
                                .message("Expecting HTTPS protocol")
                                .line(1)
                                .column(1)
                                .build(),
                        org.assertj.core.data.Index.atIndex(0))
                .contains(
                        RuleIssue.builder()
                                .message("Expecting HTTPS protocol")
                                .line(2)
                                .column(7)
                                .build(),
                        org.assertj.core.data.Index.atIndex(1))
                .contains(
                        RuleIssue.builder()
                                .message("Expecting HTTPS protocol")
                                .line(6)
                                .column(1)
                                .build(),
                        org.assertj.core.data.Index.atIndex(2))
                .hasSize(3);
    }

    @Test
    public void testValidateForgeRef() {
        assertThat(validateForgeRef(asLink("[stuff](invalidURL)"), RuleContext.DEFAULT))
                .describedAs("Invalid URL")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateForgeRef(asLink("[stuff](https://issue)"), RuleContext.DEFAULT))
                .describedAs("No forge configured")
                .isEqualTo(NO_RULE_ISSUE);

        ForgeSupport forge = ForgeSupport.builder()
                .id("f1")
                .name("")
                .moduleId("")
                .knownHostPredicate(url -> true)
                .build();

        assertThat(validateForgeRef(
                        asLink("[stuff](https://issue)"),
                        RuleContext.builder().forge(forge).build()))
                .describedAs("No link parser")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateForgeRef(
                        asLink("[stuff](https://issue)"),
                        RuleContext.builder()
                                .forge(forge.toBuilder()
                                        .linkParser(ISSUE, url -> null)
                                        .build())
                                .build()))
                .describedAs("No expected link")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateForgeRef(
                        asLink("[stuff](https://issue)"),
                        RuleContext.builder()
                                .forge(forge.toBuilder()
                                        .linkParser(ISSUE, url -> tests.heylogs.spi.MockedForgeLink.of(url, null))
                                        .build())
                                .build()))
                .describedAs("No ref parser")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateForgeRef(
                        asLink("[stuff](https://issue)"),
                        RuleContext.builder()
                                .forge(forge.toBuilder()
                                        .linkParser(ISSUE, url -> tests.heylogs.spi.MockedForgeLink.of(url, null))
                                        .refParser(ISSUE, ref -> tests.heylogs.spi.MockedForgeRef.of(true))
                                        .build())
                                .build()))
                .describedAs("Compatible ref")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateForgeRef(
                        asLink("[stuff](https://issue)"),
                        RuleContext.builder()
                                .forge(forge.toBuilder()
                                        .linkParser(ISSUE, url -> tests.heylogs.spi.MockedForgeLink.of(url, null))
                                        .refParser(ISSUE, ref -> null)
                                        .build())
                                .build()))
                .describedAs("No expected ref")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateForgeRef(
                        asLink("[stuff](https://issue)"),
                        RuleContext.builder()
                                .forge(forge.toBuilder()
                                        .linkParser(
                                                ISSUE,
                                                url -> tests.heylogs.spi.MockedForgeLink.of(
                                                        url, tests.heylogs.spi.MockedForgeRef.of(true)))
                                        .refParser(ISSUE, ref -> null)
                                        .build())
                                .build()))
                .describedAs("No found ref")
                .isEqualTo(RuleIssue.builder()
                        .message("Expecting f1 ISSUE ref MockedForgeRef(compatibility=true), found stuff")
                        .line(1)
                        .column(1)
                        .build());

        assertThat(validateForgeRef(
                        asLink("[stuff](https://issue)"),
                        RuleContext.builder()
                                .forge(forge.toBuilder()
                                        .linkParser(
                                                ISSUE,
                                                url -> tests.heylogs.spi.MockedForgeLink.of(
                                                        url, tests.heylogs.spi.MockedForgeRef.of(true)))
                                        .refParser(ISSUE, ref -> tests.heylogs.spi.MockedForgeRef.of(false))
                                        .build())
                                .build()))
                .describedAs("Incompatible ref")
                .isEqualTo(RuleIssue.builder()
                        .message(
                                "Expecting f1 ISSUE ref MockedForgeRef(compatibility=true), found MockedForgeRef(compatibility=false)")
                        .line(1)
                        .column(1)
                        .build());
    }

    @Test
    public void testValidateTagVersioning() {
        RuleContext baseContext = RuleContext.builder()
                .forge(ForgeSupport.builder()
                        .id("mocked")
                        .name("")
                        .moduleId("")
                        .knownHostPredicate(url -> url.getHost().contains("github")
                                || url.getHost().contains("host"))
                        .linkParser(ISSUE, tests.heylogs.spi.MockedForgeLink::parse)
                        .linkParser(ForgeLinkType.COMPARE, tests.heylogs.spi.MockedCompareLink::parse)
                        .build())
                .versioning(REGEX_VERSIONING)
                .tagging(new PrefixTagging())
                .build();

        Config config = Config.builder()
                .versioningOf("regex:^\\d+$")
                .taggingOf("prefix:v")
                .build();

        assertThat(config).extracting(baseContext::withConfig).satisfies(context -> {
            assertThat(validateTagVersioning(asLink("[abc](http://host/compare/v1...v2)"), context))
                    .isEqualTo(NO_RULE_ISSUE);

            assertThat(validateTagVersioning(asLink("[abc](http://host/compare/v1...HEAD)"), context))
                    .isEqualTo(NO_RULE_ISSUE);

            assertThat(validateTagVersioning(asLink("[abc](http://host/compare/HEAD...v2)"), context))
                    .isEqualTo(NO_RULE_ISSUE);

            assertThat(validateTagVersioning(asLink("[abc](http://host/compare/v1...v2BOOM)"), context))
                    .isEqualTo(RuleIssue.builder()
                            .message("Invalid head reference '2BOOM' when using versioning 'regex:^\\d+$'")
                            .line(1)
                            .column(1)
                            .build());

            assertThat(validateTagVersioning(asLink("[abc](http://host/compare/v1BOOM...v2)"), context))
                    .isEqualTo(RuleIssue.builder()
                            .message("Invalid base reference '1BOOM' when using versioning 'regex:^\\d+$'")
                            .line(1)
                            .column(1)
                            .build());
        });

        for (Config c : new Config[] {
            config.toBuilder().versioningOf(null).build(),
            config.toBuilder().taggingOf(null).build()
        })
            assertThat(c).extracting(baseContext::withConfig).satisfies(context -> {
                assertThat(validateTagVersioning(asLink("[abc](http://host/compare/v1...v2)"), context))
                        .isEqualTo(NO_RULE_ISSUE);

                assertThat(validateTagVersioning(asLink("[abc](http://host/compare/v1...HEAD)"), context))
                        .isEqualTo(NO_RULE_ISSUE);

                assertThat(validateTagVersioning(asLink("[abc](http://host/compare/HEAD...v2)"), context))
                        .isEqualTo(NO_RULE_ISSUE);

                assertThat(validateTagVersioning(asLink("[abc](http://host/compare/v1...v2BOOM)"), context))
                        .isEqualTo(NO_RULE_ISSUE);

                assertThat(validateTagVersioning(asLink("[abc](http://host/compare/v1BOOM...v2)"), context))
                        .isEqualTo(NO_RULE_ISSUE);
            });

        assertThat(Nodes.of(Node.class)
                        .descendants(using("/Main.md"))
                        .map(node -> TAG_VERSIONING.getRuleIssueOrNull(node, baseContext.withConfig(config)))
                        .filter(Objects::nonNull))
                .hasSize(13)
                .allMatch(ruleIssue -> ruleIssue.getMessage().contains("Invalid base reference"));
    }

    @Test
    public void testValidateNoOrphanRef() {
        RuleContext withoutForge = RuleContext.DEFAULT;
        RuleContext withForge = RuleContext.builder()
                .forge(ForgeSupport.builder()
                        .id("mocked")
                        .name("")
                        .moduleId("")
                        .knownHostPredicate(url -> true)
                        .refParser(
                                ISSUE,
                                text -> text.toString().startsWith("#")
                                        ? tests.heylogs.spi.MockedForgeRef.of(true)
                                        : null)
                        .build())
                .build();

        assertThat(validateNoOrphanRef(asBulletListItem("- Fixed bug."), withoutForge))
                .describedAs("Plain text ending, no issue")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateNoOrphanRef(
                        asBulletListItem("- Fixed bug [#123](https://github.com/org/repo/issues/123)"), withForge))
                .describedAs("Inline link, no issue")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateNoOrphanRef(asBulletListItem("- Fixed the bug [#123]"), withoutForge))
                .describedAs("LinkRef but no forge configured, no issue")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateNoOrphanRef(asBulletListItem("- Fixed the bug [#123]"), withForge))
                .describedAs("Orphan ForgeRef without definition")
                .isEqualTo(RuleIssue.builder()
                        .message("Orphan reference '[#123]' without explicit link")
                        .line(1)
                        .column(1)
                        .build());

        assertThat(validateNoOrphanRef(asBulletListItem("- Fixed the bug #123"), withForge))
                .describedAs("Orphan ForgeRef in plain text")
                .isEqualTo(RuleIssue.builder()
                        .message("Orphan reference '#123' without explicit link")
                        .line(1)
                        .column(1)
                        .build());

        assertThat(validateNoOrphanRef(asBulletListItem("- Fixed the bug (#123)"), withForge))
                .describedAs("Orphan ForgeRef wrapped in parentheses")
                .isEqualTo(RuleIssue.builder()
                        .message("Orphan reference '(#123)' without explicit link")
                        .line(1)
                        .column(1)
                        .build());

        assertThat(validateNoOrphanRef(asBulletListItem("- Fixed the bug {#123}"), withForge))
                .describedAs("Orphan ForgeRef wrapped in curly braces")
                .isEqualTo(RuleIssue.builder()
                        .message("Orphan reference '{#123}' without explicit link")
                        .line(1)
                        .column(1)
                        .build());

        assertThat(validateNoOrphanRef(asBulletListItem("- Fixed the bug"), withForge))
                .describedAs("Plain text with no ref token, no issue")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(Nodes.of(BulletListItem.class)
                        .descendants(using("/OrphanRef.md"))
                        .map(item -> validateNoOrphanRef(item, withForge))
                        .filter(Objects::nonNull))
                .describedAs("Orphan refs in full document")
                .contains(RuleIssue.builder()
                        .message("Orphan reference '[#123]' without explicit link")
                        .line(7)
                        .column(1)
                        .build())
                .contains(RuleIssue.builder()
                        .message("Orphan reference '#456' without explicit link")
                        .line(11)
                        .column(1)
                        .build())
                .contains(RuleIssue.builder()
                        .message("Orphan reference '(#789)' without explicit link")
                        .line(15)
                        .column(1)
                        .build())
                .hasSize(3);
    }

    @Test
    public void testValidateNoLinkBrackets() {
        assertThat(validateNoLinkBrackets(asBulletListItem("- hello.")))
                .describedAs("No link, no issue")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateNoLinkBrackets(asBulletListItem("- hello [abc](https://example.com)")))
                .describedAs("Link not surrounded by brackets, no issue")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateNoLinkBrackets(asBulletListItem("- hello ([abc](https://example.com))")))
                .describedAs("Link surrounded by parentheses")
                .isEqualTo(RuleIssue.builder()
                        .message("Expecting link without surrounding brackets")
                        .line(1)
                        .column(10)
                        .build());

        assertThat(validateNoLinkBrackets(asBulletListItem("- hello {[abc](https://example.com)}")))
                .describedAs("Link surrounded by curly braces")
                .isEqualTo(RuleIssue.builder()
                        .message("Expecting link without surrounding brackets")
                        .line(1)
                        .column(10)
                        .build());

        assertThat(validateNoLinkBrackets(asBulletListItem("- hello ([abc](https://example.com)) more")))
                .describedAs("Link in brackets but not at end of entry, no issue")
                .isEqualTo(NO_RULE_ISSUE);
    }

    @Test
    public void testValidateUnknownLinkType() {
        RuleContext withoutForge = RuleContext.DEFAULT;
        RuleContext withKnownType = RuleContext.builder()
                .forge(ForgeSupport.builder()
                        .id("mocked")
                        .name("")
                        .moduleId("")
                        .knownHostPredicate(url -> true)
                        .linkParser(ISSUE, tests.heylogs.spi.MockedForgeLink::parse)
                        .build())
                .build();
        RuleContext withUnknownType = RuleContext.builder()
                .forge(ForgeSupport.builder()
                        .id("mocked")
                        .name("")
                        .moduleId("")
                        .knownHostPredicate(url -> true)
                        .build())
                .build();

        assertThat(validateUnknownLinkType(asBulletListItem("- hello."), withKnownType))
                .describedAs("No link at end, no issue")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateUnknownLinkType(asBulletListItem("- hello [abc](http://localhost)"), withoutForge))
                .describedAs("No forge configured, no issue")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateUnknownLinkType(asBulletListItem("- hello [abc](http://localhost)"), withKnownType))
                .describedAs("Known link type, no issue")
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateUnknownLinkType(asBulletListItem("- hello [abc](http://localhost)"), withUnknownType))
                .describedAs("Unknown link type")
                .isEqualTo(RuleIssue.builder()
                        .message("Link to 'http://localhost' is of unknown type")
                        .line(1)
                        .column(9)
                        .build());

        assertThat(validateUnknownLinkType(asBulletListItem("- hello [abc](invalidURL)"), withKnownType))
                .describedAs("Invalid URL, no issue")
                .isEqualTo(NO_RULE_ISSUE);
    }

    @Test
    public void testValidateDotSpaceLinkStyle() {
        RuleContext invalidURL = RuleContext.DEFAULT;
        RuleContext validURL = RuleContext.builder()
                .forge(ForgeSupport.builder()
                        .id("mocked")
                        .name("")
                        .moduleId("")
                        .knownHostPredicate(url -> true)
                        .linkParser(ISSUE, tests.heylogs.spi.MockedForgeLink::parse)
                        .build())
                .build();

        assertThat(validateDotSpaceLinkStyle(asBulletListItem("- hello. "), invalidURL))
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateDotSpaceLinkStyle(asBulletListItem("- hello. "), validURL))
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateDotSpaceLinkStyle(asBulletListItem("- hello. [abc](http://localhost)"), invalidURL))
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateDotSpaceLinkStyle(asBulletListItem("- hello. [abc](http://localhost)"), validURL))
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateDotSpaceLinkStyle(asBulletListItem("- hello [abc](http://localhost)"), invalidURL))
                .isEqualTo(NO_RULE_ISSUE);

        assertThat(validateDotSpaceLinkStyle(asBulletListItem("- hello [abc](http://localhost)"), validURL))
                .isEqualTo(RuleIssue.builder()
                        .message("Expecting '. ' before link to issue or request, found 'o '")
                        .line(1)
                        .column(9)
                        .build());

        assertThat(validateDotSpaceLinkStyle(asBulletListItem("- hello [abc](localhost)"), validURL))
                .isEqualTo(NO_RULE_ISSUE);
    }

    @Test
    public void testMarkdownLinkInDestination() {
        String nested =
                "[https://github.com/JabRef/jabref/issues/16357](https://discourse.jabref.org/t/feature-request-custom-citation-styles-from-bst/3764)";
        assertThat(MARKDOWN_LINK_IN_DESTINATION.getRuleIssueOrNull(
                        asLink("[forum#3764](" + nested + ")"), RuleContext.DEFAULT))
                .describedAs("Issue example")
                .isEqualTo(RuleIssue.builder()
                        .message("Link destination contains Markdown link syntax")
                        .line(1)
                        .column(1)
                        .build());

        assertThat(MARKDOWN_LINK_IN_DESTINATION.getRuleIssueOrNull(
                        asLink("[link](https://example.com/path/[text](target))"), RuleContext.DEFAULT))
                .describedAs("Link-shaped text within a destination")
                .isNotNull();

        assertThat(MARKDOWN_LINK_IN_DESTINATION.getRuleIssueOrNull(
                        asLink("[link]([text](target_(section)))"), RuleContext.DEFAULT))
                .describedAs("Link-shaped destination with nested parentheses")
                .isNotNull();

        assertThat(MARKDOWN_LINK_IN_DESTINATION.getRuleIssueOrNull(
                        asLink("[link](https://example.com/path/[text])"), RuleContext.DEFAULT))
                .describedAs("Brackets without link-shaped text")
                .isNull();

        assertThat(MARKDOWN_LINK_IN_DESTINATION.getRuleIssueOrNull(
                        asLink("[link](https://example.com/path_(with_parentheses))"), RuleContext.DEFAULT))
                .describedAs("Ordinary destination with parentheses")
                .isNull();

        assertThat(MARKDOWN_LINK_IN_DESTINATION.getRuleIssueOrNull(
                        asLink("[link](https://example.com/%5Btext%5D(target))"), RuleContext.DEFAULT))
                .describedAs("Encoded brackets in destination")
                .isNull();

        assertThat(MARKDOWN_LINK_IN_DESTINATION.getRuleIssueOrNull(
                        asLink("[text](https://example.com)"), RuleContext.DEFAULT))
                .describedAs("Ordinary link")
                .isNull();

        Node document = FlexmarkIO.newParser().parse("[ref]: " + nested + "\n\n![image](" + nested + ")");
        assertThat(Nodes.of(Node.class)
                        .descendants(document)
                        .map(node -> MARKDOWN_LINK_IN_DESTINATION.getRuleIssueOrNull(node, RuleContext.DEFAULT))
                        .filter(Objects::nonNull))
                .describedAs("Reference definitions and images")
                .hasSize(2);
    }
}
