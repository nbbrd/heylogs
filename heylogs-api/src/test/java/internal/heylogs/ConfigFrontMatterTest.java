package internal.heylogs;

import static internal.heylogs.ConfigFrontMatter.fromDocument;
import static internal.heylogs.ConfigFrontMatter.fromYaml;
import static internal.heylogs.ConfigFrontMatter.toProperties;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.Collections;
import nbbrd.heylogs.Config;
import org.junit.jupiter.api.Test;

class ConfigFrontMatterTest {

    @Test
    void testFromDocument() {
        assertThat(fromDocument(FlexmarkIO.newParser()
                        .parse(lines(
                                "---",
                                "title: Changelog",
                                "heylogs:",
                                "  versioning: semver",
                                "  forge: github",
                                "  tagging: prefix:v",
                                "---",
                                "",
                                "# Changelog"))))
                .isEqualTo(Config.builder()
                        .versioningOf("semver")
                        .forgeOf("github")
                        .taggingOf("prefix:v")
                        .build());

        assertThat(fromDocument(FlexmarkIO.newParser()
                        .parse(lines("# Changelog", "", "---", "heylogs:", "  versioning: semver", "---"))))
                .isEqualTo(Config.DEFAULT);
    }

    @Test
    void testScalars() {
        assertThat(fromYaml(lines(
                        "---",
                        "heylogs:",
                        "  versioning: 'calver:YYYY.MM.DD'  # comment",
                        "  forge: \"gitlab\"",
                        "  tagging: prefix:v",
                        "---")))
                .isEqualTo(Config.builder()
                        .versioningOf("calver:YYYY.MM.DD")
                        .forgeOf("gitlab")
                        .taggingOf("prefix:v")
                        .build());
    }

    @Test
    void testLists() {
        Config expected = Config.builder()
                .ruleOf("https:OFF")
                .ruleOf("no-empty-group:WARN")
                .domainOf("git.company.com:gitlab")
                .build();

        assertThat(fromYaml(lines(
                        "heylogs:", "  rules: https:OFF,no-empty-group:WARN", "  domains: git.company.com:gitlab")))
                .isEqualTo(expected);

        assertThat(fromYaml(lines(
                        "heylogs:",
                        "  rules: [https:OFF, 'no-empty-group:WARN']",
                        "  domains: [git.company.com:gitlab]")))
                .isEqualTo(expected);

        assertThat(fromYaml(lines(
                        "heylogs:",
                        "  rules:",
                        "    - https:OFF",
                        "    # comment",
                        "    - no-empty-group:WARN",
                        "  domains:",
                        "  - git.company.com:gitlab")))
                .isEqualTo(expected);
    }

    @Test
    void testIgnoredEntries() {
        assertThat(toProperties(lines(
                        "---",
                        "title: It's mine # heylogs: no",
                        "other:",
                        "  versioning: semver",
                        "heylogs:",
                        "",
                        "  # comment",
                        "  forge:",
                        "  unknown: value",
                        "tags: [a, b]",
                        "---")))
                .containsOnlyKeys("unknown");

        assertThat(toProperties(lines("---", "title: Changelog", "---"))).isEmpty();

        assertThat(toProperties(lines(
                        "heylogs:",
                        "  forge: \"\"",
                        "  versioning: ''",
                        "  rules: []",
                        "  domains:",
                        "    - ''",
                        "    -")))
                .isEmpty();
    }

    @Test
    void testNoCatastrophicBacktracking() {
        String spaces = String.join("", Collections.nCopies(200_000, " "));
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            assertThat(toProperties(lines("---", "title: a" + spaces + "b", "---")))
                    .isEmpty();
            assertThat(toProperties(lines("heylogs:", "  versioning:" + spaces + "x\u2028")))
                    .containsEntry("versioning", "x");
            assertThat(toProperties(lines("heylogs:", "  versioning:" + spaces + "x\ry")))
                    .containsEntry("versioning", "x\ry");
        });
    }

    @Test
    void testInvalid() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> toProperties(lines("---", "heylogs: semver", "---")))
                .withMessageContaining("line 2");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> toProperties(lines("heylogs:", "  versioning:semver")))
                .withMessageContaining("line 2");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> toProperties(lines("heylogs:", "  versioning: semver", "    forge: github")))
                .withMessageContaining("line 3");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> toProperties(lines("heylogs:", "  - semver")))
                .withMessageContaining("line 2");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> toProperties(lines("heylogs:", "\tversioning: semver")))
                .withMessageContaining("line 2");

        assertThatIllegalArgumentException().isThrownBy(() -> fromYaml(lines("heylogs:", "  versioning: Not Valid")));
    }

    private static String lines(String... lines) {
        return String.join("\n", lines);
    }
}
