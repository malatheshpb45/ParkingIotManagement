package repository;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Generic file-backed CSV repository using java.nio and java.io.
 * // OOP: Generics, File I/O Persistence, and try/catch/finally resource handling
 */
public class CsvFileRepository<T, ID> implements Repository<T, ID> {

    private final Path filePath;
    private final String headerLine;
    private final Function<T, String> serializer;
    private final Function<String, T> deserializer;
    private final Function<T, ID> idExtractor;

    public CsvFileRepository(
        Path filePath,
        String headerLine,
        Function<T, String> serializer,
        Function<String, T> deserializer,
        Function<T, ID> idExtractor
    ) {
        this.filePath = filePath;
        this.headerLine = headerLine;
        this.serializer = serializer;
        this.deserializer = deserializer;
        this.idExtractor = idExtractor;
    }

    public boolean exists() {
        return Files.exists(filePath);
    }

    @Override
    public synchronized void saveAll(List<T> items) throws IOException {
        if (filePath.getParent() != null) {
            Files.createDirectories(filePath.getParent());
        }
        BufferedWriter writer = null;
        try {
            writer = Files.newBufferedWriter(filePath, StandardCharsets.UTF_8);
            if (headerLine != null && !headerLine.isBlank()) {
                writer.write(headerLine);
                writer.newLine();
            }
            for (T item : items) {
                writer.write(serializer.apply(item));
                writer.newLine();
            }
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (IOException ignored) {
                    // Best-effort close
                }
            }
        }
    }

    @Override
    public synchronized List<T> loadAll() throws IOException {
        List<T> results = new ArrayList<>();
        if (!Files.exists(filePath)) {
            return results;
        }
        BufferedReader reader = null;
        try {
            reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8);
            String line;
            boolean firstLine = true;
            while ((line = reader.readLine()) != null) {
                if (firstLine && headerLine != null && line.equals(headerLine)) {
                    firstLine = false;
                    continue;
                }
                firstLine = false;
                if (line.isBlank()) {
                    continue;
                }
                results.add(deserializer.apply(line));
            }
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException ignored) {
                    // Best-effort close
                }
            }
        }
        return results;
    }

    @Override
    public Optional<T> findById(ID id) throws IOException {
        if (id == null) {
            return Optional.empty();
        }
        for (T item : loadAll()) {
            if (id.equals(idExtractor.apply(item))) {
                return Optional.of(item);
            }
        }
        return Optional.empty();
    }

    /**
     * Escapes a single CSV field by replacing commas/newlines safely via quoting.
     */
    public static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        String sanitized = value.replace("\r", " ").replace("\n", " ");
        if (sanitized.contains(",") || sanitized.contains("\"")) {
            return "\"" + sanitized.replace("\"", "\"\"") + "\"";
        }
        return sanitized;
    }

    /**
     * Parses a CSV line supporting quoted fields with embedded commas.
     */
    public static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(ch);
                }
            } else {
                if (ch == '"') {
                    inQuotes = true;
                } else if (ch == ',') {
                    fields.add(current.toString());
                    current.setLength(0);
                } else {
                    current.append(ch);
                }
            }
        }
        fields.add(current.toString());
        return fields;
    }
}
