package lazuria.playtest;

import static org.lazuria.playtest.Expect.expect;
import static org.lazuria.playtest.Playtest.test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.jar.JarFile;
import java.util.zip.ZipFile;
import org.lazuria.playtest.PlaytestSpec;

/** Inspect the actual files a host extracts. The game stays outside this suite. */
public final class PackageSpec extends PlaytestSpec {
    private static final Path DIST = Paths.get("target/server/dist");

    @Override
    protected void define() {
        for (String name : Arrays.asList("claims", "essentials", "permissions")) {
            test(name + " ships its own entry point and leaves the API to the host", () -> {
                try (JarFile jar = new JarFile(DIST.resolve("lazuria-" + name + ".jar").toFile())) {
                    java.util.jar.Attributes main = jar.getManifest().getMainAttributes();
                    expect(main.getValue("Lazuria-Id")).toEqual(name);
                    String entry = main.getValue("Lazuria-Plugin").replace('.', '/') + ".class";
                    expect(jar.getEntry(entry) != null).toEqual(true);
                    expect(jar.stream().anyMatch(e -> e.getName().endsWith(".class")
                            && !e.getName().startsWith("lazuria/tools/" + name + "/"))).toEqual(false);
                }
            });
        }
        for (String profile : Arrays.asList("claims", "native", "auth")) {
            test(profile + " stays local and contains only its selected plugins", () -> {
                try (ZipFile zip = new ZipFile(DIST.resolve("lazuria-" + profile + "-local.zip").toFile())) {
                    java.util.List<String> entries = zip.stream().map(e -> e.getName())
                            .collect(java.util.stream.Collectors.toList());
                    expect(entries).toEqual(entries.stream().sorted().collect(java.util.stream.Collectors.toList()));
                    expect(zip.getEntry("server.jar") != null).toEqual(true);
                    expect(text(zip, "server.properties").contains("\nserver-ip=127.0.0.1\n")).toEqual(true);
                    expect(zip.stream().anyMatch(e -> e.getName().startsWith("mods/") && !e.isDirectory())).toEqual(false);
                    expect(zip.stream().filter(e -> e.getName().startsWith("plugins/") && e.getName().endsWith(".jar"))
                            .count()).toEqual(profile.equals("claims") ? 1L : 3L);
                    for (String name : Arrays.asList("claims", "essentials", "permissions")) {
                        if (profile.equals("claims") && !name.equals("claims")) continue;
                        String jar = "lazuria-" + name + ".jar";
                        expect(Arrays.equals(bytes(zip, "plugins/" + jar), Files.readAllBytes(DIST.resolve(jar)))).toEqual(true);
                    }
                    boolean auth = profile.equals("auth");
                    expect(text(zip, "lazuria.toml").contains("player_auth = true")).toEqual(auth);
                    expect(zip.getEntry("auth/accounts.txt") != null).toEqual(auth);
                    if (auth) expect(text(zip, "auth/accounts.txt")).toEqual("lazuria-accounts-v1\n");
                }
            });
        }
    }

    private static byte[] bytes(ZipFile zip, String name) throws IOException {
        try (InputStream in = zip.getInputStream(zip.getEntry(name))) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) != -1;) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private static String text(ZipFile zip, String name) throws IOException {
        return new String(bytes(zip, name), java.nio.charset.StandardCharsets.UTF_8);
    }
}
