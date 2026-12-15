package internal.heylogs.cli;

import static java.util.Collections.emptyList;

import com.vladsch.flexmark.util.ast.Document;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.List;
import lombok.NonNull;
import nbbrd.heylogs.*;
import nbbrd.heylogs.spi.*;
import org.jspecify.annotations.Nullable;
import picocli.CommandLine;

@lombok.Getter
public class ConfigOptions {

    @CommandLine.Option(
            names = {"-t", "--tagging"},
            paramLabel = "<id:arg>",
            description =
                    "Specify the tagging used to control the tag references. Valid values: ${COMPLETION-CANDIDATES}.",
            completionCandidates = TaggingCandidates.class,
            converter = TaggingConverter.class)
    private TaggingConfig tagging;

    @CommandLine.Option(
            names = {"-v", "--versioning"},
            paramLabel = "<id:arg>",
            description =
                    "Specify the versioning used to control the version references. Valid values: ${COMPLETION-CANDIDATES}.",
            completionCandidates = VersioningCandidates.class,
            converter = VersioningConverter.class)
    private VersioningConfig versioning;

    @CommandLine.Option(
            names = {"-g", "--forge"},
            paramLabel = "<id>",
            description = "Specify the forge used to host the versions. Valid values: ${COMPLETION-CANDIDATES}.",
            completionCandidates = ForgeCandidates.class,
            converter = ForgeConverter.class)
    private ForgeConfig forge;

    @CommandLine.Option(
            names = {"-u", "--rule"},
            paramLabel = "<id:severity>",
            description = "Specify the rule severity used to check changelogs. Valid values: ${COMPLETION-CANDIDATES}.",
            completionCandidates = RuleCandidates.class,
            converter = RuleConverter.class)
    private List<RuleConfig> rules;

    @CommandLine.Option(
            names = {"-m", "--domain"},
            paramLabel = "<domain:forge>",
            description = "Specify the forge used for a specific domain.",
            converter = DomainConverter.class)
    private List<DomainConfig> domains;

    @CommandLine.Option(
            names = {"--no-config"},
            description = "Ignore heylogs.properties configuration files and changelog front matter.")
    private boolean noConfig;

    public Config getConfig() {
        return Config.builder()
                .tagging(tagging)
                .versioning(versioning)
                .forge(forge)
                .rules(rules != null ? rules : emptyList())
                .domains(domains != null ? domains : emptyList())
                .build();
    }

    /**
     * Gets configuration by first loading from heylogs.properties files in the directory hierarchy,
     * then merging with command-line options (CLI options take precedence).
     * If --no-config is specified, only command-line options are used.
     *
     * @param directory the directory to start searching for config files (typically the parent of the changelog file)
     * @return the merged configuration
     */
    public Config getConfigFromDirectory(@Nullable Path directory) {
        if (noConfig) {
            // Ignore config file, only use command-line options
            return getConfig();
        }
        return Config.loadFromDirectory(directory).mergeWith(getConfig());
    }

    /**
     * Gets configuration by first loading from heylogs.properties files in the directory hierarchy,
     * then merging with the changelog front matter and finally with command-line options
     * (CLI options take precedence over front matter that takes precedence over files).
     * If --no-config is specified, only command-line options are used.
     *
     * @param directory the directory to start searching for config files (typically the parent of the changelog file)
     * @param document  the changelog document that might contain front matter
     * @return the merged configuration
     */
    public Config getConfigFromChangelog(@Nullable Path directory, @NonNull Document document) {
        if (noConfig) {
            // Ignore config file and front matter, only use command-line options
            return getConfig();
        }
        return Config.loadFromDirectory(directory)
                .mergeWith(Config.loadFromFrontMatter(document))
                .mergeWith(getConfig());
    }

    public static final class VersioningCandidates implements Iterable<String> {

        @Override
        public @NonNull Iterator<String> iterator() {
            return VersioningLoader.load().stream()
                    .map(Versioning::getVersioningId)
                    .iterator();
        }
    }

    public static final class VersioningConverter implements CommandLine.ITypeConverter<VersioningConfig> {

        @Override
        public VersioningConfig convert(String value) {
            return VersioningConfig.parse(value);
        }
    }

    public static final class TaggingCandidates implements Iterable<String> {

        @Override
        public @NonNull Iterator<String> iterator() {
            return TaggingLoader.load().stream().map(Tagging::getTaggingId).iterator();
        }
    }

    public static final class TaggingConverter implements CommandLine.ITypeConverter<TaggingConfig> {

        @Override
        public TaggingConfig convert(String value) {
            return TaggingConfig.parse(value);
        }
    }

    public static final class ForgeCandidates implements Iterable<String> {

        @Override
        public @NonNull Iterator<String> iterator() {
            return ForgeLoader.load().stream().map(Forge::getForgeId).iterator();
        }
    }

    public static final class ForgeConverter implements CommandLine.ITypeConverter<ForgeConfig> {

        @Override
        public ForgeConfig convert(String value) {
            return ForgeConfig.parse(value);
        }
    }

    public static final class RuleCandidates implements Iterable<String> {

        @Override
        public @NonNull Iterator<String> iterator() {
            return RuleLoader.load().stream().map(Rule::getRuleId).iterator();
        }
    }

    public static final class RuleConverter implements CommandLine.ITypeConverter<RuleConfig> {

        @Override
        public RuleConfig convert(String value) {
            return RuleConfig.parse(value);
        }
    }

    public static final class DomainConverter implements CommandLine.ITypeConverter<DomainConfig> {

        @Override
        public DomainConfig convert(String value) {
            return DomainConfig.parse(value);
        }
    }
}
