package lazuria.playtest;

import static org.lazuria.playtest.Expect.expect;
import static org.lazuria.playtest.Playtest.test;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.ServiceLoader;
import java.util.jar.JarFile;
import org.lazuria.playtest.PlaytestSpec;

/** Exercise the installed provider through the actual launcher JAR without starting the game. */
public final class FirstStartSpec extends PlaytestSpec {
    private static final Path JAR = Paths.get("target/server/dist/server.jar");

    @Override
    protected void define() {
        test("server.jar contains only the launcher, open plugins and initial settings", () -> {
            try (JarFile jar = new JarFile(JAR.toFile())) {
                expect(jar.getManifest().getMainAttributes().getValue("Main-Class"))
                        .toEqual("lazuria.tools.installer.HostStarter");
                expect(jar.getEntry("META-INF/NOTICES") != null).toEqual(true);
                expect(jar.getEntry("META-INF/LICENSE") != null).toEqual(true);
                expect(jar.stream().filter(e -> e.getName().endsWith(".jar")).count()).toEqual(6L);
                expect(jar.stream().anyMatch(e -> e.getName().startsWith("net/minecraft/")
                        || e.getName().startsWith("lazuria-installer/pack/"))).toEqual(false);
            }
        });

        test("first launch seeds the three plugins and keeps edits on restart", () -> {
            Path dir = Files.createTempDirectory("server-profile");
            prepare(dir);
            expect(Files.readAllLines(dir.resolve("server.properties")).contains("server-ip=127.0.0.1")).toEqual(true);
            expect(Files.readAllLines(dir.resolve("auth/accounts.txt"))).toEqual(Arrays.asList("lazuria-accounts-v1"));
            for (String name : Arrays.asList("claims", "essentials", "permissions")) {
                String file = "lazuria-" + name + ".jar";
                expect(Arrays.equals(Files.readAllBytes(dir.resolve("plugins").resolve(file)),
                        Files.readAllBytes(JAR.resolveSibling(file)))).toEqual(true);
            }
            Path props = dir.resolve("server.properties");
            List<String> custom = Arrays.asList("server-port=25575", "server-ip=127.0.0.1");
            Files.write(props, custom, StandardCharsets.UTF_8);
            prepare(dir);
            expect(Files.readAllLines(props)).toEqual(custom);
            Files.delete(dir.resolve("auth/accounts.txt"));
            refused(dir);
            expect(Files.exists(dir.resolve("auth/accounts.txt"))).toEqual(false);
        });

        test("first launch leaves existing worlds alone", () -> {
            Path dir = Files.createTempDirectory("existing-server");
            Files.createDirectory(dir.resolve("saves"));
            refused(dir);
            expect(Files.exists(dir.resolve("auth"))).toEqual(false);
        });
    }

    private static void refused(Path dir) throws Exception {
        try {
            prepare(dir);
            throw new AssertionError("Refusal expected");
        } catch (java.lang.reflect.InvocationTargetException expected) {
            expect(expected.getCause() instanceof IOException).toEqual(true);
        }
    }

    private static void prepare(Path dir) throws Exception {
        try (URLClassLoader loader = new URLClassLoader(new URL[] {JAR.toUri().toURL()}, null)) {
            Class<?> service = loader.loadClass("lazuria.tools.installer.HostStarter$Profile");
            Object profile = ServiceLoader.load(service, loader).iterator().next();
            service.getMethod("prepare", Path.class).invoke(profile, dir);
        }
    }
}
