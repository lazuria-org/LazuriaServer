package lazuria.multiplayer.plugins;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Comparator;

/** Each test has its own temporary server folder. No player installation is used. */
public final class RunTests {
    private RunTests() { }

    public static void main(String[] args) throws Exception {
        if (args.length > 0) {
            verifyDistribution();
            System.out.println("server discovery: manifests and role grants passed");
            return;
        }
        int passed = 0;
        for (Class<?> suite : new Class<?>[] { PluginTests.class, NativePluginTests.class }) {
            Method[] methods = suite.getDeclaredMethods();
            Arrays.sort(methods, Comparator.comparing(Method::getName));
            for (Method method : methods) {
                if (!method.getName().startsWith("test") || !Modifier.isStatic(method.getModifiers())) continue;
                try {
                    method.invoke(null);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError("Failed " + method, e.getCause());
                }
                passed++;
            }
        }
        System.out.println("server tests: " + passed + " passed, 0 failed");
    }

    private static void verifyDistribution() throws Exception {
        NativeFixture f = new NativeFixture();
        Files.delete(f.root.resolve("permissions.properties"));
        Path plugins = Files.createDirectory(f.root.resolve("plugins"));
        for (String id : Arrays.asList("claims", "essentials", "permissions")) {
            String name = "lazuria-" + id + ".jar";
            Files.copy(Paths.get("target/server/dist", name), plugins.resolve(name));
        }
        Files.copy(Paths.get("src/plugins/permissions/roles.properties"),
                Files.createDirectory(plugins.resolve("permissions")).resolve("roles.properties"));
        f.runtime = new PluginRuntime(f);
        try {
            f.runtime.start(f.root, true);
            f.command("Alex", "claim", "= Alex");
            f.command("Alex", "sethome", "Saved home home.");
            f.command("Alex", "perm reload", "Permission denied.");
        } finally {
            f.runtime.close();
        }
    }
}
