import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.tools.ToolProvider;

/** JDK 21 source launcher. No network, repository discovery or shared dependency cache. */
public final class Build {
    static final Path DIST = Path.of("target/server/dist");
    static final List<String> PLUGINS = List.of("claims", "essentials", "permissions");
    static final Properties LOCK = new Properties();
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    public static void main(String[] args) throws Exception {
        boolean presets = args.length == 3 && args[0].equals("presets");
        boolean friends = args.length == 4 && args[0].equals("friends");
        boolean verify = args.length == 2 && args[0].equals("verify-loader");
        if (!presets && !friends && !verify && !(args.length == 1 && List.of("check", "dist").contains(args[0]))) {
            System.err.println("Usage: server check | dist | playtest | verify-loader LOADER_DIR | friends GAME_DIR BORON_JAR NEW_FOLDER | presets PACKS_REPO NEW_FOLDER");
            System.exit(2);
        }
        try (var in = Files.newInputStream(Path.of("prebuilt/loader.properties"))) {
            LOCK.load(in);
        }
        String revision = LOCK.getProperty("commit", "");
        if (!revision.matches("[0-9a-f]{40}")) throw new IOException("Invalid Loader commit in prebuilt/loader.properties");
        Path api = dependency("plugin-api");
        Path kit = dependency("plugin-testkit");
        Path installer = dependency("loader-installer");
        if (verify) {
            verifyLoader(Path.of(args[1]), revision, List.of(api, kit, installer));
            return;
        }
        Files.createDirectories(DIST);
        Path work = Files.createTempDirectory(DIST.getParent(), "build-");
        try {
            List<Path> tests = new ArrayList<>(List.of(api, kit));
            for (String id : PLUGINS) {
                Path plugin = Path.of("src/plugins", id);
                Path classes = work.resolve(id);
                compile(plugin.resolve("java"), classes, List.of(api));
                Path file = DIST.resolve("lazuria-" + id + ".jar");
                archive(classes, plugin, file);
                tests.add(file);
            }
            Path test = work.resolve("test");
            compile(Path.of("src/test/java"), test, tests);
            tests.add(test);
            run(List.of(JAVA, "-Djava.io.tmpdir=" + work.toAbsolutePath(), "-cp", classpath(tests),
                    "lazuria.multiplayer.plugins.RunTests"));
            // PluginFiles enforces the entry point's origin. Only the host and fixtures belong on this classpath.
            run(List.of(JAVA, "-Djava.io.tmpdir=" + work.toAbsolutePath(), "-cp", classpath(List.of(api, kit, test)),
                    "lazuria.multiplayer.plugins.RunTests", "discovery"));
            if (!args[0].equals("check")) {
                var pack = new ArrayList<>(List.of(JAVA, "src/tools/release/Profiles.java",
                        installer.toString(), work.toString(), DIST.toString()));
                if (friends) pack.addAll(Arrays.asList(args).subList(1, args.length));
                run(pack);
                if (presets) run(List.of(JAVA, "src/tools/release/Presets.java", installer.toString(),
                        DIST.resolve("server.jar").toString(), work.toString(), args[1], args[2]));
            }
        } finally {
            try (var files = Files.walk(work)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            }
        }
    }

    /** Optional maintainer check. Normal builds only read the three local JARs. */
    static void verifyLoader(Path root, String revision, List<Path> jars) throws Exception {
        String head = git(root, "rev-parse", "HEAD");
        if (!revision.equals(head)) throw new IOException("Expected Loader " + revision + " but found " + head);
        if (!git(root, "status", "--porcelain").isEmpty()) throw new IOException("Use a clean Loader checkout");
        for (Path jar : jars) {
            Path rebuilt = root.resolve("target/loader/dist").resolve(jar.getFileName());
            if (!Files.isRegularFile(rebuilt)) throw new IOException("Missing " + rebuilt + ". Run ./lazuria check first.");
            if (Files.mismatch(jar, rebuilt) != -1) throw new IOException("Different Loader artifact: " + rebuilt);
        }
        System.out.println("Verified Loader " + revision + " and all three pinned JARs.");
    }

    static String git(Path root, String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "-C", root.toAbsolutePath().toString()));
        command.addAll(List.of(args));
        var process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        String value;
        try (var out = process.getInputStream()) {
            value = new String(out.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).strip();
        }
        if (process.waitFor() != 0) throw new IOException("Cannot check Loader revision in " + root);
        return value;
    }

    static Path dependency(String name) throws Exception {
        String version = LOCK.getProperty("version");
        if (version == null || !version.matches("[0-9]+[.][0-9]+[.][0-9]+")) throw new IOException("Invalid loader version");
        Path jar = Path.of("prebuilt", "lazuria-" + name + "-" + version + ".jar");
        var digest = MessageDigest.getInstance("SHA-256");
        if (!HexFormat.of().formatHex(digest.digest(Files.readAllBytes(jar))).equals(LOCK.getProperty(name))) {
            throw new IOException("SHA-256 mismatch for " + jar + ". Restore the pinned Loader release.");
        }
        return jar;
    }

    static void run(List<String> command) throws Exception {
        int exit = new ProcessBuilder(command).inheritIO().start().waitFor();
        if (exit != 0) throw new IOException("Command failed (" + exit + "): " + command.get(1));
    }

    static String classpath(List<Path> paths) {
        return String.join(File.pathSeparator, paths.stream().map(Path::toString).toList());
    }

    static void compile(Path source, Path dest, List<Path> jars) throws IOException {
        Files.createDirectories(dest);
        var args = new ArrayList<>(List.of("--release", "8", "-encoding", "UTF-8", "-Xlint:all,-options",
                "-Werror", "-implicit:none", "-proc:none", "-cp", classpath(jars), "-d", dest.toString()));
        try (var paths = Files.walk(source)) {
            paths.map(Path::toString).filter(s -> s.endsWith(".java")).sorted().forEach(args::add);
        }
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, args.toArray(String[]::new)) != 0) {
            throw new IOException("Compile failed for " + source);
        }
    }

    static void archive(Path classes, Path plugin, Path output) throws IOException {
        Map<String, Path> entries = new TreeMap<>();
        try (var walk = Files.walk(classes)) {
            walk.filter(Files::isRegularFile).forEach(p -> entries.put(classes.relativize(p).toString().replace('\\', '/'), p));
        }
        entries.put("META-INF/MANIFEST.MF", plugin.resolve("manifest.mf"));
        entries.put("META-INF/LICENSE", Path.of("LICENSE"));
        try (var zip = new ZipOutputStream(Files.newOutputStream(output))) {
            for (var item : entries.entrySet()) {
                var entry = new ZipEntry(item.getKey());
                entry.setTimeLocal(java.time.LocalDateTime.of(2020, 1, 1, 0, 0));
                zip.putNextEntry(entry);
                Files.copy(item.getValue(), zip);
                zip.closeEntry();
            }
        }
    }
}
