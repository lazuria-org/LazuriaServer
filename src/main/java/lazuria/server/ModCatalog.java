package lazuria.server;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;

/** A read-only inventory. Only the Loader can resolve dependencies and shared classes. */
final class ModCatalog {
    private static final String INTERNAL = "mods/lazuria-loader-b1.7.3-client-0.1.0.jar";
    static final String HOST_ONLY = "mods/mod_MangoHostSettings.zip";
    final Path root;
    final List<String> files;
    final List<String> order;
    final boolean listed;

    ModCatalog(Path dir) throws IOException {
        root = dir;
        order = order(dir);
        listed = present(dir.resolve("jarmods.list"));
        files = new ArrayList<>(order);
        Set<String> ordinary = archives(dir, "mods");
        ordinary.removeAll(order);
        ordinary.remove(INTERNAL);
        files.addAll(ordinary);
    }

    static boolean present(Path path) throws IOException {
        if (Files.isSymbolicLink(path)) throw new IOException("Unexpected link at " + path);
        return !Files.notExists(path, LinkOption.NOFOLLOW_LINKS);
    }

    static String validate(String path) throws IOException {
        if (!path.matches("(mods|jarmods)/[^/\\\\:\\p{Cntrl}<>\"|?*]+[.](?i:jar|zip)")
                || path.equals(INTERNAL) || path.equals("jarmods/" + HOST_ONLY.substring(5))) {
            throw new IOException("Expected a relative archive path inside mods/ or jarmods/");
        }
        return path;
    }

    private static Set<String> archives(Path dir, String folder) throws IOException {
        Set<String> paths = new TreeSet<>();
        Path base = dir.resolve(folder);
        if (present(base)) {
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(base)) {
                for (Path file : stream) {
                    String name = folder + "/" + file.getFileName();
                    if (name.equals(INTERNAL) || !name.matches(".+[.](?i:jar|zip)")) continue;
                    if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                        throw new IOException("Expected a regular archive at " + name);
                    }
                    paths.add(validate(name));
                }
            }
        }
        return paths;
    }

    static List<String> order(Path dir) throws IOException {
        List<String> names = new ArrayList<>();
        Set<String> unlisted = archives(dir, "jarmods");
        Path list = dir.resolve("jarmods.list");
        if (present(list)) {
            Set<String> seen = new HashSet<>();
            for (String raw : lines(list)) {
                String line = raw.trim().replace('\\', '/');
                if (line.isEmpty() || line.startsWith("#")) continue;
                while (line.startsWith("./")) line = line.substring(2);
                String name = validate(line);
                if (!seen.add(name.toLowerCase(Locale.ROOT))) throw new IOException("Duplicate in jarmods.list: " + name);
                Path file = dir.resolve(name);
                if (!present(file.getParent()) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException("Missing archive from jarmods.list: " + name);
                }
                names.add(name);
                unlisted.remove(name);
            }
        }
        if (!unlisted.isEmpty()) throw new IOException("Add " + unlisted.iterator().next()
                + " to jarmods.list in pack order, one relative path per line.");
        return names;
    }

    static List<String> lines(Path file) throws IOException {
        if (!present(file) || !Files.isRegularFile(file) || Files.size(file) > 1048576) {
            throw new IOException("Expected a text file up to 1 MiB: " + file);
        }
        return Files.readAllLines(file, StandardCharsets.UTF_8);
    }

    void print() throws IOException {
        System.out.println("Mod inventory on disk: " + files.size() + " archives, " + order.size() + " ordered jar mods.");
        Set<String> identities = new HashSet<>();
        for (String name : files) {
            try (JarFile jar = new JarFile(root.resolve(name).toFile(), false)) {
                Manifest manifest = jar.getManifest();
                String version = manifest == null ? null : manifest.getMainAttributes().getValue(Attributes.Name.IMPLEMENTATION_VERSION);
                ZipEntry fabric = jar.getEntry("fabric.mod.json");
                String id = null;
                if (fabric != null && fabric.getSize() >= 0 && fabric.getSize() <= 65536) {
                    byte[] data = new byte[(int) fabric.getSize()];
                    try (InputStream in = jar.getInputStream(fabric)) {
                        new java.io.DataInputStream(in).readFully(data);
                    }
                    String json = new String(data, StandardCharsets.UTF_8);
                    id = field(json, "id");
                    if (field(json, "version") != null) version = field(json, "version");
                }
                if (id != null && !identities.add(id)) System.out.println("Warning: duplicate Fabric ID " + id);
                System.out.println(name + (id == null ? "" : " " + id) + " version "
                        + (version == null ? "unknown" : version.replaceAll("\\p{Cntrl}", "?"))
                        + (HOST_ONLY.equals(name) ? " (server only)" : ""));
            } catch (IOException e) {
                throw new IOException("Unreadable archive " + name, e);
            }
        }
        Path report = root.resolve("resolver-report.txt");
        if (present(report)) {
            System.out.println("Last Loader report (restart after changes):");
            for (String line : lines(report)) {
                if (line.startsWith("ecosystem ")) System.out.println(line.split(" ", 3)[1]);
                else if (!line.startsWith("lazuria.resolve.")) System.out.println(line.replaceAll("\\p{Cntrl}", "?"));
            }
        }
    }

    private static String field(String json, String key) {
        Matcher match = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([\\w.+~:-]+)\"").matcher(json);
        return match.find() ? match.group(1) : null;
    }
}
