package nbbrd.heylogs.cli;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Arrays.asList;
import static java.util.Collections.singletonList;
import static org.assertj.core.api.Assertions.assertThat;

import _test.CommandWatcher;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

public class CheckCommandTest {

    @Test
    public void testHelp() {
        CommandLine cmd = new CommandLine(new CheckCommand());
        CommandWatcher watcher = CommandWatcher.on(cmd);

        assertThat(cmd.execute("--help")).isEqualTo(CommandLine.ExitCode.USAGE);
        assertThat(watcher.getOut()).isEmpty();
        assertThat(watcher.getErr()).isNotEmpty();
    }

    @Test
    public void testValidContent(@TempDir Path temp) throws IOException {
        CommandLine cmd = new CommandLine(new CheckCommand());
        CommandWatcher watcher = CommandWatcher.on(cmd);

        Path src = temp.resolve("src.md");
        Files.write(src, singletonList("# Changelog"));

        Path out = temp.resolve("out.txt");

        assertThat(cmd.execute(src.toString(), "-o", out.toString())).isEqualTo(CommandLine.ExitCode.OK);
        assertThat(watcher.getOut()).isEmpty();
        assertThat(watcher.getErr()).isEmpty();

        assertThat(out).content(UTF_8).contains("No problem");
    }

    @Test
    public void testInvalidContent(@TempDir Path temp) throws IOException {
        CommandLine cmd = new CommandLine(new CheckCommand());
        CommandWatcher watcher = CommandWatcher.on(cmd);

        Path src = temp.resolve("src.md");
        Files.write(src, singletonList("Changelog"));

        Path out = temp.resolve("out.txt");

        assertThat(cmd.execute(src.toString(), "-o", out.toString())).isEqualTo(CommandLine.ExitCode.SOFTWARE);
        assertThat(watcher.getOut()).isEmpty();
        assertThat(watcher.getErr()).isEmpty();

        assertThat(out).content(UTF_8).contains("Missing Changelog heading");
    }

    @Test
    public void testFrontMatterConfig(@TempDir Path temp) throws IOException {
        Path src = temp.resolve("src.md");
        Files.write(src, asList("---", "heylogs:", "  rules: [for-humans:OFF]", "---", "", "Changelog"));

        Path out = temp.resolve("out.txt");

        assertThat(new CommandLine(new CheckCommand()).execute(src.toString(), "-o", out.toString()))
                .describedAs("front matter applies")
                .isEqualTo(CommandLine.ExitCode.OK);

        Files.write(temp.resolve("heylogs.properties"), asList("config.stopBubbling=true", "rules=for-humans:ERROR"));

        assertThat(new CommandLine(new CheckCommand()).execute(src.toString(), "-o", out.toString()))
                .describedAs("front matter overrides properties file")
                .isEqualTo(CommandLine.ExitCode.OK);

        assertThat(new CommandLine(new CheckCommand())
                        .execute(src.toString(), "-o", out.toString(), "-u", "for-humans:ERROR"))
                .describedAs("command-line options override front matter")
                .isEqualTo(CommandLine.ExitCode.SOFTWARE);

        assertThat(new CommandLine(new CheckCommand()).execute(src.toString(), "-o", out.toString(), "--no-config"))
                .describedAs("--no-config ignores front matter")
                .isEqualTo(CommandLine.ExitCode.SOFTWARE);
    }
}
