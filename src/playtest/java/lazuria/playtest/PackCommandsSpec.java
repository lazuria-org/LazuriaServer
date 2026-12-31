package lazuria.playtest;

import static org.lazuria.playtest.Expect.expect;
import static org.lazuria.playtest.Playtest.test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.lazuria.playtest.PlaytestSpec;

/** Use the public entry point and harmless synthetic archives. Never contact a remote service. */
public final class PackCommandsSpec extends PlaytestSpec {
    private static final Path JAR = Paths.get("target/server/dist/server.jar").toAbsolutePath();

    @Override
    protected void define() {
        test("init preserves discovery and reports missing or duplicate overlays", () -> {
            Path root = fresh();
            expect(Files.isDirectory(root.resolve("mods"))).toEqual(true);
            expect(Files.isDirectory(root.resolve("jarmods"))).toEqual(true);
            expect(Files.exists(root.resolve("jarmods.list"))).toEqual(false);
            expect(read(root.resolve("lazuria.toml")).contains("allow_vanilla = \"auto\"")).toEqual(true);
            archive(root, "jarmods/patch.zip");
            expect(run(root, false, "modlist").contains("jarmods.list")).toEqual(true);
            put(root, "jarmods.list", "jarmods/patch.zip\njarmods/patch.zip\n");
            expect(run(root, false, "init").contains("Duplicate")).toEqual(true);
            put(root, "jarmods.list", "../auth/accounts.txt\n");
            run(root, false, "exportpack");
            put(root, "jarmods.list", "jarmods/absent.jar\n");
            expect(run(root, false, "modlist").contains("Missing")).toEqual(true);
        });

        test("Prism export preserves order and keeps host state out of the instance", () -> {
            Path root = fresh();
            archive(root, "mods/Example mod.jar");
            archive(root, "mods/mod_MangoHostSettings.zip");
            archive(root, "jarmods/Z.zip");
            archive(root, "jarmods/A.jar");
            put(root, "jarmods.list", "# local notes\njarmods/Z.zip\njarmods/A.jar\n");
            put(root, "lazuria.toml", "[mods.prefer]\nexample = \"1.2.5\"\n[host]\npassword = \"private\"\n");
            put(root, "client-files/config/share.cfg", "ok");
            put(root, "config/private.cfg", "secret");
            String inventory = run(root, true, "modlist");
            expect(inventory.contains("example version 2.5")).toEqual(true);
            expect(inventory.contains("duplicate Fabric ID")).toEqual(true);
            run(root, true, "exportpack");
            Path folder = output(root);
            try (ZipFile zip = new ZipFile(folder.resolve("client.zip").toFile())) {
                String game = ".minecraft/";
                expect(zip.getEntry(game + "mods/Example mod.jar") != null).toEqual(true);
                expect(zip.getEntry(game + "config/share.cfg") != null).toEqual(true);
                expect(zip.stream().anyMatch(e -> e.getName().matches(".*(auth/|plugins/|private.cfg|MangoHost|server.properties).*")))
                        .toEqual(false);
                expect(entry(zip, game + "jarmods.list")).toEqual("jarmods/Z.zip\njarmods/A.jar\n");
                String toml = entry(zip, game + "lazuria.toml");
                expect(toml.contains("example = \"1.2.5\"") && toml.contains("join_tls = \"friends\"")
                        && !toml.contains("private")).toEqual(true);
            }
            String manifest = folder.resolve("mods.tsv").toString();
            run(root, true, "verifymods", manifest, ".");
            put(root, "mods/Example mod.jar", "changed");
            expect(run(root, false, "verifymods", manifest, ".").contains("SHA-256 mismatch")).toEqual(true);
        });

        test("manifest is opt-in and rejects invalid sources and unapproved downloads", () -> {
            Path root = fresh();
            archive(root, "mods/sample.jar");
            put(root, "mod-sources.tsv", "mods/sample.jar\thttp://example.invalid/mod.jar\n");
            run(root, false, "exportpack", "--manifest-only");
            put(root, "mod-sources.tsv", "mods/sample.jar\thttps://example.invalid/mod.jar\n");
            run(root, true, "exportpack", "--manifest-only");
            Path folder = output(root);
            expect(Files.exists(folder.resolve("client.zip"))).toEqual(false);
            String file = folder.resolve("mods.tsv").toString();
            run(root, false, "fetchmods", file, "unused", "example.invalid");
            run(root, false, "fetchmods", file, "unused", "other.invalid", "--confirm");
            expect(Files.exists(root.resolve("unused"))).toEqual(false);
            put(root, "bad.tsv", read(Paths.get(file)).replace("mods/sample.jar", "mods/../sample.jar"));
            run(root, false, "verifymods", "bad.tsv", ".");
        });
    }

    private static String entry(ZipFile zip, String name) throws IOException {
        try (java.io.InputStream in = zip.getInputStream(zip.getEntry(name))) {
            return read(in);
        }
    }

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static String read(java.io.InputStream in) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] data = new byte[4096];
        for (int n; (n = in.read(data)) >= 0;) bytes.write(data, 0, n);
        return bytes.toString("UTF-8");
    }

    private static Path fresh() throws Exception {
        Path root = Files.createTempDirectory("pack-tools-");
        run(root, true, "init");
        return root;
    }

    private static Path output(Path root) throws IOException {
        try (java.util.stream.Stream<Path> dirs = Files.list(root.resolve("exports"))) {
            return dirs.filter(p -> Files.isRegularFile(p.resolve("mods.tsv"))).findFirst().get();
        }
    }

    private static void put(Path root, String name, String text) throws IOException {
        Files.createDirectories(root.resolve(name).getParent());
        Files.write(root.resolve(name), text.getBytes(StandardCharsets.UTF_8));
    }

    private static void archive(Path root, String name) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(root.resolve(name)))) {
            zip.putNextEntry(new ZipEntry("fabric.mod.json"));
            zip.write("{\"id\":\"example\",\"version\":\"2.5\"}".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
    }

    private static String run(Path root, boolean success, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(Arrays.asList(Paths.get(System.getProperty("java.home"), "bin", "java").toString(),
                "-jar", JAR.toString()));
        cmd.addAll(Arrays.asList(args));
        Process process = new ProcessBuilder(cmd).directory(root.toFile()).redirectErrorStream(true).start();
        String text;
        try (java.io.InputStream in = process.getInputStream()) { text = read(in); }
        if ((process.waitFor() == 0) != success) throw new AssertionError(text);
        return text;
    }
}
