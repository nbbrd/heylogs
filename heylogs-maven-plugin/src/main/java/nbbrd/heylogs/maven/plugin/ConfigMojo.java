package nbbrd.heylogs.maven.plugin;

import com.vladsch.flexmark.util.ast.Document;
import internal.heylogs.maven.plugin.MojoParameterParsing;
import java.nio.file.Path;
import java.util.List;
import lombok.NonNull;
import nbbrd.heylogs.Config;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Parameter;
import org.jspecify.annotations.Nullable;

@lombok.Getter
@lombok.Setter
abstract class ConfigMojo extends HeylogsMojo {

    @Parameter(property = "heylogs.tagging")
    private String tagging;

    @Parameter(property = "heylogs.versioning")
    private String versioning;

    @Parameter(property = "heylogs.forge")
    private String forge;

    @Parameter(property = "heylogs.rules")
    private List<String> rules;

    @Parameter(property = "heylogs.domains")
    private List<String> domains;

    @Parameter(property = "heylogs.noConfig", defaultValue = "false")
    private boolean noConfig;

    @MojoParameterParsing
    protected @NonNull Config toConfig(Path inputFile) throws MojoExecutionException {
        return toConfig(inputFile, null);
    }

    @MojoParameterParsing
    protected @NonNull Config toConfig(Path inputFile, @Nullable Document document) throws MojoExecutionException {
        try {
            // Build mojo parameters config
            Config mojoConfig = Config.builder()
                    .taggingOf(tagging)
                    .versioningOf(versioning)
                    .forgeOf(forge)
                    .rulesOf(rules)
                    .domainsOf(domains)
                    .build();

            if (noConfig) {
                // Ignore config file and front matter, only use mojo parameters
                return mojoConfig;
            }

            // Load config from file hierarchy starting from input file's parent directory
            Config fileConfig = Config.loadFromDirectory(Config.resolveStartDir(inputFile));

            // Merge with front matter and then with mojo parameters taking precedence
            return fileConfig.mergeWith(loadFromFrontMatter(document)).mergeWith(mojoConfig);
        } catch (IllegalArgumentException ex) {
            throw new MojoExecutionException("Invalid config parameter", ex);
        }
    }

    private static @NonNull Config loadFromFrontMatter(@Nullable Document document) throws MojoExecutionException {
        try {
            return document != null ? Config.loadFromFrontMatter(document) : Config.DEFAULT;
        } catch (IllegalArgumentException ex) {
            throw new MojoExecutionException("Invalid config in front matter: " + ex.getMessage(), ex);
        }
    }
}
