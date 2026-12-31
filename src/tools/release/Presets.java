import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Private inputs are read only on this explicit maintainer command. Output is never part of dist. */
public final class Presets {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    static final List<String> NAMES = List.of("mangopack", "silverpack", "both");
    final Path installer, jar, work, packs, output;

    Presets(String[] args) throws IOException {
        installer = Path.of(args[0]).toRealPath();
        jar = Path.of(args[1]).toRealPath();
        work = Path.of(args[2]).toRealPath();
        packs = Path.of(args[3]).toRealPath();
        Path requested = Path.of(args[4]).toAbsolutePath().normalize();
        output = requested.getParent().toRealPath().resolve(requested.getFileName());
        if (output.startsWith(Path.of("").toRealPath()) || output.startsWith(packs)) {
            throw new IOException("Choose a private destination outside both repositories");
        }
        Files.createDirectory(output);
    }

    public static void main(String[] args) throws Exception {
        var build = new Presets(args);
        for (String name : NAMES) build.assemble(name);
    }

    void assemble(String name) throws Exception {
        Path tmp = Files.createDirectory(work.resolve(name));
        Path game = Files.createDirectory(tmp.resolve("game"));
        Path server = Files.createDirectory(tmp.resolve("server"));
        Path dest = Files.createDirectory(output.resolve(name));
        List<String> options = new ArrayList<>();
        List<String> layers = name.equals("both") ? NAMES : List.of(name);
        String title = "";
        for (String layer : layers) {
            Path root = packs.resolve("packs").resolve(layer);
            var props = new Properties();
            try (var in = Files.newBufferedReader(root.resolve("pack.properties"))) { props.load(in); }
            String parents = layer.equals("both") ? "mangopack silverpack" : "";
            if (!parents.equals(props.getProperty("extends", ""))) throw new IOException("Review layer order: " + layer);
            title = props.getProperty("name") + " " + props.getProperty("version");
            if (props.containsKey("java")) options.add(props.getProperty("java"));
            overlay(root.resolve("game"), game);
            Path sounds = root.resolve("mojang.tsv");
            if (Files.exists(sounds)) sounds(sounds, game);
        }
        String config = Files.readString(game.resolve("lazuria.toml")).replace("\r\n", "\n");
        if (!config.endsWith("[host]\njoin = true\n")) throw new IOException("Review client host settings: " + name);
        String shared = config.substring(0, config.indexOf("[host]"));
        Files.writeString(game.resolve("lazuria.toml"), config + "join_tls = \"friends\"\n");
        List<String> command = new ArrayList<>(List.of(JAVA, "-jar", installer.toString(), "prism",
                "--out", dest.resolve("client.zip").toString(), "--pack", game.toString(),
                "--name", title, "--java", "21"));
        if (!options.isEmpty()) command.addAll(List.of("--java-args", String.join(" ", options)));
        run(tmp, command);
        overlay(game, server);
        Files.delete(server.resolve("lazuria.toml"));
        for (String layer : layers) {
            Path extra = packs.resolve("packs").resolve(layer).resolve("server");
            if (Files.exists(extra)) overlay(extra, server);
        }
        Files.copy(jar, server.resolve("server.jar"));
        run(server, List.of(JAVA, "-jar", "server.jar", "init"));
        Path toml = server.resolve("lazuria.toml");
        Files.writeString(toml, shared + Files.readString(toml));
        run(server, List.of(JAVA, "-jar", "server.jar", "exportpack", "--manifest-only"));
        Path export;
        try (var folders = Files.list(server.resolve("exports"))) { export = folders.findFirst().orElseThrow(); }
        Files.move(export.resolve("mods.tsv"), dest.resolve("mods.tsv"));
        String order = "-";
        if (Files.exists(export.resolve("jarmods.list"))) {
            order = hash(export.resolve("jarmods.list"));
            Files.delete(export.resolve("jarmods.list"));
        }
        Files.delete(export);
        Files.delete(server.resolve("exports"));
        run(server, List.of(JAVA, "-jar", "server.jar", "verifymods", dest.resolve("mods.tsv").toString(), game.toString()));
        Files.write(server.resolve(".lazuria-preset"), List.of(hash(dest.resolve("mods.tsv")), order, hash(dest.resolve("client.zip"))));
        archive(server, dest.resolve("server.zip"));
        List<String> hashes = new ArrayList<>();
        for (String file : List.of("server.zip", "client.zip", "mods.tsv")) hashes.add(hash(dest.resolve(file)) + "  " + file);
        Files.write(dest.resolve("SHA256SUMS.txt"), hashes);
        Files.writeString(dest.resolve("README.txt"), title + " - private playtest, Java 21\n\n"
                + "Host: extract server.zip into a new server/ folder. Keep client.zip beside that folder.\n"
                + "Run java -jar server.jar there. Wait for Done. Type stop before editing server.properties.\n"
                + "Default address: 127.0.0.1. For a trusted Tailscale or Hamachi group, clear server-ip and restart.\n"
                + "Check the startup address. Never forward a plaintext game port. Use disposable worlds.\n"
                + "Players: import client.zip into Prism Launcher. Use your own Minecraft account and a unique test password.\n"
                + "Use /register password password once and /login password on return. Beta chat is plaintext.\n"
                + "When reporting a bug include pack, action, expected result and what happened. Keep logs and accounts private.\n"
                + "Do not redistribute these archives. Unofficial project, not approved by Mojang or Microsoft.\n");
        System.out.println("Private preset: " + dest);
    }

    static void run(Path dir, List<String> args) throws Exception {
        if (new ProcessBuilder(args).directory(dir.toFile()).inheritIO().start().waitFor() != 0) {
            throw new IOException("Failed " + args.get(3) + " in " + dir);
        }
    }

    static void overlay(Path from, Path to) throws IOException {
        try (var files = Files.walk(from)) {
            for (Path path : files.sorted().toList()) {
                if (Files.isSymbolicLink(path)) throw new IOException("Unexpected link in preset: " + path);
                if (Files.isDirectory(path)) continue;
                String name = from.relativize(path).toString().replace('\\', '/');
                if (name.matches("(?i)(auth|saves|world|plugins|exports|logs|versions|backups|\\.git)(/.*)?"
                        + "|.*\\.(p12|pfx|key|pem|log)|ops\\.txt|server\\.(jar|properties)|\\.lazuria-.*")) {
                    throw new IOException("Expected a clean pack source; found " + name);
                }
                Path target = to.resolve(name);
                Files.createDirectories(target.getParent());
                Files.copy(path, target, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    void sounds(Path index, Path game) throws Exception {
        for (String row : Files.readAllLines(index)) {
            String[] fields = row.split("\t");
            if (fields.length != 3 || !fields[1].matches("[a-f0-9]{40}") || !fields[0].startsWith("resources/")
                    || !game.resolve(fields[0]).normalize().startsWith(game.resolve("resources"))) {
                throw new IOException("Invalid resource index");
            }
            Path source = packs.resolve("local/mojang").resolve(fields[1]);
            if (Files.isSymbolicLink(source) || Files.size(source) != Long.parseLong(fields[2])
                    || !digest("SHA-1", source).equals(fields[1])) throw new IOException("Check cached sound " + fields[0]);
            Path target = game.resolve(fields[0]);
            Files.createDirectories(target.getParent());
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    static String hash(Path path) throws Exception { return digest("SHA-256", path); }

    static String digest(String algorithm, Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance(algorithm);
        try (var in = new java.security.DigestInputStream(Files.newInputStream(path), digest)) {
            in.transferTo(java.io.OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    static void archive(Path root, Path output) throws IOException {
        try (var zip = new ZipOutputStream(Files.newOutputStream(output)); var files = Files.walk(root)) {
            for (Path path : files.sorted(Comparator.naturalOrder()).toList()) {
                if (path.equals(root)) continue;
                boolean dir = Files.isDirectory(path);
                var entry = new ZipEntry(root.relativize(path).toString().replace('\\', '/') + (dir ? "/" : ""));
                entry.setTime(0);
                zip.putNextEntry(entry);
                if (!dir) Files.copy(path, zip);
                zip.closeEntry();
            }
        }
    }
}
