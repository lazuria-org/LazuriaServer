package lazuria.tools.essentials;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/** Publish a changed key only after the file has been successfully replaced. */
final class Store {
    private final Path file;
    private Properties live;

    Store(Path file) throws IOException {
        this.file = file;
        live = load(file);
    }

    static Properties load(Path file) throws IOException {
        Properties entries = new Properties();
        if (!Files.notExists(file)) {
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                entries.load(in);
            }
        }
        return entries;
    }

    static Properties settings(Path file, String defaults) throws IOException {
        if (Files.notExists(file)) {
            Files.write(file, defaults.getBytes(StandardCharsets.UTF_8), java.nio.file.StandardOpenOption.CREATE_NEW);
        }
        return load(file);
    }

    static int number(String value, int min, int max) {
        int number = Integer.parseInt(value.trim());
        if (number < min || number > max) throw new IllegalArgumentException("Out of range " + value);
        return number;
    }

    String get(String key) { return live.getProperty(key); }

    List<String> names(String prefix) {
        List<String> names = new ArrayList<>();
        for (String key : live.stringPropertyNames()) {
            if (key.startsWith(prefix)) names.add(key.substring(prefix.length()));
        }
        Collections.sort(names);
        return names;
    }

    void put(String key, String value) throws IOException {
        Properties next = new Properties();
        next.putAll(live);
        if (value == null) next.remove(key);
        else next.setProperty(key, value);
        Path temp = Files.createTempFile(file.getParent(), "essentials-", ".tmp");
        try {
            try (Writer out = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                next.store(out, "LazuriaEssentials");
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            live = next;
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
