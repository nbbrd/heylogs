package nbbrd.heylogs.cli;

import static internal.heylogs.cli.MarkdownInputSupport.newMarkdownInputSupport;
import static nbbrd.console.picocli.text.TextOutputSupport.newTextOutputSupport;
import static nbbrd.heylogs.spi.FormatSupport.resolveFormatId;

import com.vladsch.flexmark.util.ast.Document;
import internal.heylogs.cli.*;
import java.io.Writer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import nbbrd.console.picocli.FileOutputOptions;
import nbbrd.console.picocli.text.TextOutputSupport;
import nbbrd.heylogs.Check;
import nbbrd.heylogs.Config;
import nbbrd.heylogs.Heylogs;
import nbbrd.heylogs.spi.FormatType;
import picocli.CommandLine;
import picocli.CommandLine.Command;

@Command(name = "check", description = "Check format.")
public final class CheckCommand implements Callable<Integer> {

    @CommandLine.Mixin
    private MultiChangelogInputOptions input;

    @CommandLine.Mixin
    private FileOutputOptions output;

    @CommandLine.Mixin
    private ConfigOptions configOptions;

    @CommandLine.Mixin
    private FormatOptions formatOptions;

    @Override
    public Integer call() throws Exception {
        Heylogs heylogs = Heylogs.ofServiceLoader();

        // Load config from file hierarchy, using first input file's parent directory
        Path firstInputFile =
                input.getFiles().isEmpty() ? null : input.getFiles().get(0);
        Path configDir = Config.resolveStartDir(firstInputFile);

        MarkdownInputSupport inputSupport = newMarkdownInputSupport();

        List<Check> list = new ArrayList<>();
        for (Path file : input.getAllFiles(inputSupport::accept)) {
            Document document = inputSupport.readDocument(file);
            list.add(Check.builder()
                    .source(inputSupport.getName(file))
                    .problems(heylogs.check(document, configOptions.getConfigFromChangelog(configDir, document)))
                    .build());
        }

        TextOutputSupport outputSupport = newTextOutputSupport();
        Path outputFile = output.getFile();
        String formatId = resolveFormatId(
                formatOptions.getFormat(), heylogs, outputSupport::isStdoutFile, outputFile, FormatType.PROBLEMS);

        try (Writer writer = outputSupport.newBufferedWriter(outputFile)) {
            heylogs.formatProblems(formatId, writer, list);
        }

        return list.stream().anyMatch(Check::hasErrors) ? CommandLine.ExitCode.SOFTWARE : CommandLine.ExitCode.OK;
    }
}
