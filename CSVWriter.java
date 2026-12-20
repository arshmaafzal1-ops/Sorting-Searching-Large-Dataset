import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Writes sorted data files and appends rows to the results CSV files. */
public final class CSVWriter {
    private CSVWriter() {}

    /** Writes header + all records (complete original lines) to a new CSV file. */
    public static void writeRecords(Path file, String header, DatasetRecord[] records) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        try (BufferedWriter w = new BufferedWriter(
                Files.newBufferedWriter(file, StandardCharsets.ISO_8859_1), 1 << 20)) {
            w.write(header);
            w.write('\n');
            for (DatasetRecord r : records) {
                w.write(r.line);
                w.write('\n');
            }
        }
    }

    /** Appends one line to a results file; writes the header first if the file is new/empty. */
    public static void appendLine(Path file, String headerIfNew, String line) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        boolean isNew = !Files.exists(file) || Files.size(file) == 0;
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.ISO_8859_1,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            if (isNew) {
                w.write(headerIfNew);
                w.write('\n');
            }
            w.write(line);
            w.write('\n');
        }
    }

    public static void writeText(Path file, String text) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }
}
