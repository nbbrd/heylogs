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
import nbbrd.heylogs.Config;
import nbbrd.heylogs.Heylogs;
import nbbrd.heylogs.Scan;
import nbbrd.heylogs.spi.FormatType;
import picocli.CommandLine;
import picocli.CommandLine.Command;

@Command(name = "scan", description = "Summarize content.")
public final class ScanCommand implements Callable<Void> {

    @CommandLine.Mixin
    private MultiChangelogInputOptions input;

    @CommandLine.Mixin
    private FileOutputOptions output;

    @CommandLine.Mixin
    private FormatOptions formatOptions;

    @CommandLine.Mixin
    private ConfigOptions configOptions;

    @Override
    public Void call() throws Exception {
        Heylogs heylogs = Heylogs.ofServiceLoader();

        MarkdownInputSupport inputSupport = newMarkdownInputSupport();

        List<Scan> list = new ArrayList<>();
        for (Path file : input.getAllFiles(inputSupport::accept)) {
            Document document = inputSupport.readDocument(file);
            Config config = configOptions.getConfigFromChangelog(Config.resolveStartDir(file), document);
            list.add(Scan.builder()
                    .source(inputSupport.getName(file))
                    .summary(heylogs.scan(document, config))
                    .build());
        }

        TextOutputSupport outputSupport = newTextOutputSupport();
        Path outputFile = output.getFile();
        String formatId = resolveFormatId(
                formatOptions.getFormat(), heylogs, outputSupport::isStdoutFile, outputFile, FormatType.STATUS);

        try (Writer writer = outputSupport.newBufferedWriter(outputFile)) {
            heylogs.formatStatus(formatId, writer, list);
        }

        return null;
    }
}
