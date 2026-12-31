package lazuria.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import lazuria.tools.installer.HostStarter;

/** Offline operator tools. Only modlist and exportpack are forwarded by the local console. */
final class PackCommands {
    private PackCommands() {}

    static boolean run(FirstStart profile, String[] args) throws IOException {
        Path dir = Paths.get("").toAbsolutePath().normalize();
        switch (args[0]) {
            case "init":
                if (args.length != 1) break;
                profile.prepare(dir);
                System.out.println("Server folders ready. Run java -jar server.jar to play.");
                return true;
            case "modlist":
                if (args.length != 1) break;
                new ModCatalog(dir).print();
                return true;
            case "exportpack":
                if (args.length != 1 && !(args.length == 2 && args[1].equals("--manifest-only"))) break;
                export(new ModCatalog(dir), args.length == 2);
                return true;
            case "verifymods":
                if (args.length != 3) break;
                ModManifest.check(Paths.get(args[1]), Paths.get(args[2]), null);
                return true;
            case "fetchmods":
                if (args.length != 5 || !args[4].equals("--confirm")) break;
                ModManifest.check(Paths.get(args[1]), Paths.get(args[2]),
                        new HashSet<>(Arrays.asList(args[3].toLowerCase(Locale.ROOT).split(","))));
                return true;
            default:
                return false;
        }
        throw new IOException("Usage: java -jar server.jar init | modlist | exportpack [--manifest-only] | "
                + "verifymods MANIFEST DIR | fetchmods MANIFEST NEW_DIR APPROVED_HOSTS --confirm");
    }

    private static void export(ModCatalog mods, boolean manifestOnly) throws IOException {
        Path base = mods.root.resolve("exports");
        if (!ModCatalog.present(base)) Files.createDirectory(base);
        Path output = Files.createTempDirectory(base, "pack-");
        Path manifest = output.resolve("mods.tsv");
        ModManifest.create(mods, manifest);
        if (mods.listed) Files.write(output.resolve("jarmods.list"),
                (String.join("\n", mods.order) + "\n").getBytes(StandardCharsets.UTF_8));
        System.out.println("Manifest: " + manifest);
        if (manifestOnly) return;
        Path preset = mods.root.resolve(".lazuria-preset");
        Path client = output.resolve("client.zip");
        if (ModCatalog.present(preset)) {
            List<String> pins = ModCatalog.lines(preset);
            Path original = mods.root.resolveSibling("client.zip");
            if (pins.size() != 3 || !pins.get(0).equals(ModManifest.hash(manifest))
                    || !pins.get(1).equals(mods.listed ? ModManifest.hash(output.resolve("jarmods.list")) : "-")
                    || !ModCatalog.present(original) || !pins.get(2).equals(ModManifest.hash(original))) {
                throw new IOException("This preset needs its matching client.zip beside the server folder. "
                        + "Rebuild the preset if you changed the pack.");
            }
            Files.copy(original, client);
        } else {
            Path stage = Files.createTempDirectory(output, "client-");
            try {
                for (String name : mods.files) {
                    if (!ModCatalog.HOST_ONLY.equals(name)) copy(mods.root.resolve(name), stage.resolve(name));
                }
                if (mods.listed) copy(output.resolve("jarmods.list"), stage.resolve("jarmods.list"));
                ModManifest.check(manifest, stage, null);
                settings(mods.root, stage);
                HostStarter.exportClient(stage, client, "Lazuria Server (Beta 1.7.3)");
            } finally {
                try (Stream<Path> files = Files.walk(stage)) {
                    for (Path path : (Iterable<Path>) files.sorted(Comparator.reverseOrder())::iterator) Files.delete(path);
                }
            }
        }
        System.out.println("Private Prism instance: " + client);
        System.out.println("Check permissions before sharing. Never send the server folder to players.");
    }

    private static void copy(Path from, Path to) throws IOException {
        if (!Files.isRegularFile(from, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Expected file " + from);
        Files.createDirectories(to.getParent());
        Files.copy(from, to);
    }

    private static void settings(Path root, Path stage) throws IOException {
        // Never copy a live host configuration. Carry only explicit client files and simple compatibility choices.
        Path extra = root.resolve("client-files");
        if (ModCatalog.present(extra)) {
            try (Stream<Path> paths = Files.walk(extra)) {
                for (Path file : (Iterable<Path>) paths::iterator) {
                    if (Files.isSymbolicLink(file)) throw new IOException("Unexpected link in client-files/");
                    if (Files.isDirectory(file)) continue;
                    String name = extra.relativize(file).toString().replace('\\', '/');
                    if (!name.startsWith("config/") && !name.equals("mod-options.properties")) {
                        throw new IOException("Only config/ and mod-options.properties belong in client-files/");
                    }
                    copy(file, stage.resolve(name));
                }
            }
        }
        Path config = root.resolve("lazuria.toml");
        List<String> lines = new ArrayList<>();
        boolean keep = false;
        if (ModCatalog.present(config)) {
            for (String raw : ModCatalog.lines(config)) {
                String text = raw.split("#", 2)[0].trim();
                if (text.startsWith("[")) {
                    keep = text.matches("\\[(mods\\.prefer|ids|bridge125|recipes)\\]");
                    if (keep) lines.add(text);
                } else if (keep && text.matches("[\\w.-]+\\s*=\\s*(true|false|[0-9]+|\"[\\w.+-]+\")")) {
                    lines.add(text);
                }
            }
        }
        lines.addAll(Arrays.asList("[host]", "join = true", "join_tls = \"friends\""));
        Files.write(stage.resolve("lazuria.toml"), lines, StandardCharsets.UTF_8);
    }
}
