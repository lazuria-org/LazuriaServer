package lazuria.server;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import lazuria.tools.installer.HostStarter;

/** Loaded by the dedicated launcher, before backups, TLS setup and game downloads. */
public final class FirstStart implements HostStarter.Profile {
    private static final String MARKER = ".lazuria-server";
    private static final String[] REQUIRED = {"auth/accounts.txt", "lazuria.toml", "plugins/lazuria-claims.jar",
            "plugins/lazuria-essentials.jar", "plugins/lazuria-permissions.jar", "plugins/permissions/roles.properties",
            "plugins/claims/settings.properties", "permissions.properties", "auth/reserved.txt"};

    @Override
    public boolean tools() { return true; }

    @Override
    public boolean command(String[] args) throws IOException {
        return PackCommands.run(this, args);
    }

    @Override
    public void prepare(Path dir) throws IOException {
        if (exists(dir.resolve(MARKER))) {
            for (String name : REQUIRED) {
                if (!Files.isRegularFile(dir.resolve(name), LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException("Missing " + name + ". Restore the server from a backup before starting.");
                }
            }
            folders(dir);
            return;
        }

        // A deleted identity store must never turn an existing world into an open registration server.
        for (String name : Arrays.asList("saves", "world", "level.dat", "auth", "plugins", "permissions.properties",
                "lazuria.toml", "host-build.txt", "backups")) {
            if (exists(dir.resolve(name))) {
                throw new IOException("Found " + name + ". Start this preview in a new folder. Existing files were left alone.");
            }
        }
        folders(dir);
        Files.createDirectory(dir.resolve("auth"));
        Files.createDirectory(dir.resolve("plugins"));
        Files.createDirectory(dir.resolve("plugins/permissions"));
        Files.createDirectory(dir.resolve("plugins/claims"));
        for (String name : REQUIRED) copy(dir, name);
        if (!exists(dir.resolve("server.properties"))) copy(dir, "server.properties");
        Files.write(dir.resolve(MARKER), Arrays.asList("LazuriaServer 1"), StandardOpenOption.CREATE_NEW);
        System.out.println("Lazuria Server created the account store and installed Claims, Essentials and Permissions.");
        System.out.println("Use stop before editing server.properties. Keep this folder and its backups private.");
    }

    private static void folders(Path dir) throws IOException {
        for (String name : Arrays.asList("mods", "jarmods")) {
            Path path = dir.resolve(name);
            if (!exists(path)) Files.createDirectory(path);
            if (!Files.isDirectory(path)) throw new IOException("Expected directory " + path);
        }
        ModCatalog.order(dir);
    }

    private static boolean exists(Path path) throws IOException {
        if (Files.isSymbolicLink(path)) throw new IOException("Use a real server directory. Unexpected link at " + path);
        return !Files.notExists(path, LinkOption.NOFOLLOW_LINKS);
    }

    private static void copy(Path dir, String name) throws IOException {
        try (InputStream in = FirstStart.class.getResourceAsStream("/lazuria-server/defaults/" + name)) {
            if (in == null) throw new IOException("Incomplete server.jar. Missing default for " + name);
            Files.copy(in, dir.resolve(name));
        }
    }
}
