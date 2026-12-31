import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Assemble new folders from an allowlist. Never inspect a populated game or server installation. */
public final class Profiles {
    static final Path LOCAL = Path.of("src/profiles/local");
    static final Path FRIENDS = Path.of("src/profiles/experimental");
    static final Path PLUGINS = Path.of("src/plugins");
    final Path work, dist, server;
    final String installer;

    Profiles(String[] args) {
        installer = args[0];
        work = Path.of(args[1]);
        dist = Path.of(args[2]);
        server = work.resolve("server");
    }

    public static void main(String[] args) throws Exception {
        var release = new Profiles(args);
        release.base();
        if (args.length == 3) release.local();
        else release.friends(Path.of(args[3]), Path.of(args[4]), Path.of(args[5]));
    }

    void install(String... args) throws Exception {
        var java = Path.of(System.getProperty("java.home"), "bin", "java");
        var cmd = new ArrayList<>(List.of(java.toString(), "-jar", installer));
        cmd.addAll(Arrays.asList(args));
        if (new ProcessBuilder(cmd).inheritIO().start().waitFor() != 0) throw new IOException("Installer failed");
    }

    void base() throws Exception {
        Files.createDirectories(server.resolve("plugins"));
        install("host", "--out", server.resolve("server.jar").toString());
        Files.copy(Path.of("LICENSE"), server.resolve("LICENSE"));
        plugin("claims");
    }

    void plugin(String name) throws IOException {
        String jar = "lazuria-" + name + ".jar";
        Files.copy(dist.resolve(jar), server.resolve("plugins").resolve(jar));
    }

    void suite() throws IOException {
        plugin("essentials");
        plugin("permissions");
        Files.createDirectory(server.resolve("plugins/claims"));
        Files.createDirectory(server.resolve("plugins/permissions"));
        Files.copy(PLUGINS.resolve("permissions/roles.properties"), server.resolve("plugins/permissions/roles.properties"));
        Files.writeString(server.resolve("plugins/claims/settings.properties"), "max-chunks=16\nallow-members=false\n");
        Files.writeString(server.resolve("permissions.properties"), "# Role grants live in plugins/permissions/roles.properties\n");
        for (String name : List.of("essentials", "permissions")) {
            String guide = Files.readString(PLUGINS.resolve(name + "/README.md"))
                    .replaceAll("(?m)^See \\[build and verification\\].*\\n?", "")
                    .replace("(roles.properties)", "(plugins/permissions/roles.properties)");
            Files.writeString(server.resolve(name.toUpperCase(java.util.Locale.ROOT) + ".md"), guide);
        }
    }

    void accounts() throws IOException {
        Files.createDirectory(server.resolve("auth"));
        Files.writeString(server.resolve("auth/accounts.txt"), "lazuria-accounts-v1\n");
    }

    void local() throws Exception {
        Files.createDirectory(server.resolve("mods"));
        Files.createDirectory(server.resolve("bridges"));
        for (String name : List.of("server.properties", "lazuria.toml")) Files.copy(LOCAL.resolve(name), server.resolve(name));
        Files.writeString(server.resolve("permissions.properties"), "*.claims.self=true\n");
        String claims = Files.readString(PLUGINS.resolve("claims/README.md"));
        claims = claims.substring(0, claims.indexOf("## Source"));
        Files.writeString(server.resolve("CLAIMS.md"), claims.replace("[decision order](../permissions/README.md)", "decision order"));
        zip(dist.resolve("lazuria-claims-local.zip"));
        suite();
        Files.writeString(server.resolve("CLAIMS.md"), claims.replace("../permissions/README.md", "PERMISSIONS.md"));
        zip(dist.resolve("lazuria-native-local.zip"));
        accounts();
        Files.writeString(server.resolve("auth/reserved.txt"), "# One reserved name per line\n");
        Files.writeString(server.resolve("lazuria.toml"), Files.readString(LOCAL.resolve("lazuria.toml"))
                + "player_auth = true\nopen_registration = true\n");
        Files.copy(LOCAL.resolve("ACCOUNTS.md"), server.resolve("ACCOUNTS.md"));
        zip(dist.resolve("lazuria-auth-local.zip"));
        standalone();
        sums(dist, "server.jar", "lazuria-claims.jar", "lazuria-essentials.jar", "lazuria-permissions.jar",
                "lazuria-claims-local.zip", "lazuria-native-local.zip", "lazuria-auth-local.zip");
    }

    /** Build the public host from explicit resources only. No third-party pack input is read. */
    void standalone() throws IOException {
        Path host = server.resolve("server.jar");
        Path classes = Files.createDirectory(work.resolve("profile"));
        var args = new ArrayList<>(List.of("--release", "8",
                "-encoding", "UTF-8", "-proc:none", "-Xlint:all,-options", "-Werror", "-classpath", host.toString(),
                "-d", classes.toString()));
        try (var sources = Files.walk(Path.of("src/main/java"))) {
            sources.filter(f -> f.toString().endsWith(".java")).sorted().map(Path::toString).forEach(args::add);
        }
        int code = javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, args.toArray(String[]::new));
        if (code != 0) throw new IOException("Cannot compile the first-start profile");
        var entries = new java.util.TreeMap<String, byte[]>();
        try (var zip = new java.util.zip.ZipFile(host.toFile())) {
            for (var entry : java.util.Collections.list(zip.entries())) {
                try (var in = zip.getInputStream(entry)) {
                    entries.put(entry.getName(), in.readAllBytes());
                }
            }
        }
        try (var output = Files.walk(classes)) {
            for (Path file : output.filter(f -> f.toString().endsWith(".class")).toList()) {
                entries.put(classes.relativize(file).toString().replace('\\', '/'), Files.readAllBytes(file));
            }
        }
        entries.put("META-INF/services/lazuria.tools.installer.HostStarter$Profile",
                "lazuria.server.FirstStart\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String prefix = "lazuria-server/defaults/";
        for (String name : List.of("server.properties", "lazuria.toml")) {
            entries.put(prefix + name, Files.readAllBytes(Path.of("src/profiles/standalone", name)));
        }
        // These files come from the empty local profile built in this run.
        for (String name : List.of("plugins/lazuria-claims.jar", "plugins/lazuria-essentials.jar",
                "plugins/lazuria-permissions.jar", "permissions.properties", "plugins/permissions/roles.properties",
                "plugins/claims/settings.properties", "auth/accounts.txt", "auth/reserved.txt")) {
            entries.put(prefix + name, Files.readAllBytes(server.resolve(name)));
        }
        Path output = dist.resolve("server.jar");
        try (var zip = new ZipOutputStream(Files.newOutputStream(output))) {
            for (var item : entries.entrySet()) {
                var entry = new ZipEntry(item.getKey());
                entry.setTimeLocal(java.time.LocalDateTime.of(2020, 1, 1, 0, 0));
                zip.putNextEntry(entry);
                zip.write(item.getValue());
                zip.closeEntry();
            }
        }
        System.out.println("Built " + output);
    }

    void friends(Path game, Path boron, Path output) throws Exception {
        Path guest = work.resolve("guest");
        Path mods = Files.createDirectories(guest.resolve("mods"));
        Files.copy(game.resolve("mod-options.properties"), guest.resolve("mod-options.properties"));
        try (var files = Files.list(game.resolve("mods"))) {
            for (Path file : files.filter(p -> p.getFileName().toString().matches(".+[.](jar|zip)")).toList()) {
                Files.copy(file, mods.resolve(file.getFileName()));
            }
        }
        Files.copy(boron, mods.resolve("boron.jar"));
        if (!fingerprint(guest).equals(Files.readString(FRIENDS.resolve("pack.sha256")).trim()))
            throw new IOException("RC3 expects the pinned SilverPack inputs and Boron. Check the clean pack folder.");
        Files.writeString(guest.resolve("lazuria.toml"), "[host]\njoin = true\njoin_tls = \"friends\"\n");
        Files.createDirectory(server.resolve("mods"));
        try (var files = Files.list(mods)) {
            for (Path file : files.toList()) Files.copy(file, server.resolve("mods").resolve(file.getFileName()));
        }
        Files.copy(guest.resolve("mod-options.properties"), server.resolve("mod-options.properties"));
        suite();
        accounts();
        for (String name : List.of("reserved.txt", "acme.properties.example"))
            Files.copy(FRIENDS.resolve(name), server.resolve("auth").resolve(name));
        for (String name : List.of("server.properties", "lazuria.toml", "README.md", "KNOWN-ISSUES.md"))
            Files.copy(FRIENDS.resolve(name), server.resolve(name));
        String guide = Files.readString(PLUGINS.resolve("claims/README.md"));
        Files.writeString(server.resolve("CLAIMS.md"), guide.substring(guide.indexOf("## Who owns"), guide.indexOf("## Source"))
                .replace("../permissions/README.md", "PERMISSIONS.md"));
        Path stage = Files.createDirectory(work.resolve("release"));
        install("prism", "--out", stage.resolve("client.zip").toString(), "--pack", guest.toString(),
                "--name", "Lazuria Experimental 0.1 RC3", "--java", "21");
        zip(stage.resolve("server.zip"));
        for (String name : List.of("README.md", "KNOWN-ISSUES.md")) Files.copy(server.resolve(name), stage.resolve(name));
        sums(stage, "client.zip", "server.zip", "README.md", "KNOWN-ISSUES.md");
        Files.createDirectory(output);
        try (var files = Files.list(stage)) {
            for (Path file : files.toList()) Files.copy(file, output.resolve(file.getFileName()));
        }
        System.out.println("Private release written to " + output);
    }

    static String hash(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    static String fingerprint(Path root) throws Exception {
        StringBuilder records = new StringBuilder();
        try (var files = Files.walk(root)) {
            for (String path : files.filter(Files::isRegularFile)
                    .map(p -> root.relativize(p).toString().replace('\\', '/')).sorted().toList()) {
                records.append(hash(Files.readAllBytes(root.resolve(path)))).append("  ").append(path).append('\n');
            }
        }
        return hash(records.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    static void sums(Path root, String... names) throws Exception {
        StringBuilder records = new StringBuilder();
        for (String name : names) records.append(hash(Files.readAllBytes(root.resolve(name)))).append("  ").append(name).append('\n');
        Files.writeString(root.resolve("SHA256SUMS.txt"), records);
    }

    void zip(Path file) throws IOException {
        try (var files = Files.walk(server); var zip = new ZipOutputStream(Files.newOutputStream(file))) {
            // Path ordering is case-insensitive on Windows. Sort normalized ZIP names on every OS.
            var paths = files.filter(p -> !p.equals(server))
                    .map(p -> server.relativize(p).toString().replace('\\', '/') + (Files.isDirectory(p) ? "/" : ""))
                    .sorted().toList();
            for (String name : paths) {
                var entry = new ZipEntry(name);
                entry.setTimeLocal(java.time.LocalDateTime.of(2020, 1, 1, 0, 0));
                zip.putNextEntry(entry);
                if (!entry.isDirectory()) Files.copy(server.resolve(name), zip);
                zip.closeEntry();
            }
        }
        System.out.println("Built " + file);
    }
}
