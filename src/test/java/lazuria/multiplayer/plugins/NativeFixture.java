package lazuria.multiplayer.plugins;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lazuria.multiplayer.plugins.api.ServerPlugin;
import lazuria.multiplayer.plugins.api.ServerPlugin.Grant;
import lazuria.multiplayer.plugins.api.ServerPlugin.Position;
import lazuria.tools.claims.Claims;
import lazuria.tools.essentials.Essentials;
import lazuria.tools.permissions.Permissions;

final class NativeFixture implements ServerPlugin.Access {
    final Path root;
    final Path claims, essentials, permissions;
    final List<String> messages = new ArrayList<>();
    final Map<String, Position> positions = new HashMap<>();
    final Timer timer = new Timer();
    PluginRuntime runtime;
    boolean blocked, full, uncertain;
    int deliveries;

    NativeFixture() throws Exception {
        root = Files.createTempDirectory("native-host");
        claims = Files.createDirectory(root.resolve("claims"));
        essentials = Files.createDirectory(root.resolve("essentials"));
        permissions = Files.createDirectory(root.resolve("permissions"));
        Files.write(root.resolve("permissions.properties"), Arrays.asList("*.claims.self=true",
                "*.essentials.home=true", "*.essentials.back=true", "*.essentials.spawn=true", "*.essentials.warp=true",
                "*.essentials.tpa=true", "*.essentials.kit=true", "*.essentials.kit.starter=true",
                "*.essentials.chat=true", "*.essentials.info=true"));
        positions.put("Alex", new Position(0, -1, 70, 12));
        positions.put("Eve", new Position(0, 33, 80, 43));
        positions.put("Boss", new Position(0, 0, 65, 0));
    }

    void boot() throws Exception {
        if (runtime != null) runtime.close();
        runtime = new PluginRuntime(this);
        runtime.start(root, false);
        runtime.add("claims", claims, new Claims(), null);
        runtime.add("essentials", essentials, new Essentials(timer), null);
        runtime.add("permissions", permissions, new Permissions(), null);
    }

    static final class Timer extends Clock {
        long seconds = 1000000;
        public ZoneOffset getZone() { return ZoneOffset.UTC; }
        public Clock withZone(java.time.ZoneId zone) { throw new UnsupportedOperationException(); }
        public Instant instant() { return Instant.ofEpochSecond(seconds); }
    }

    void command(String who, String command, String expected) {
        messages.clear();
        String label = command.split(" ")[0];
        String route = runtime.commands().entrySet().stream().filter(e -> e.getValue().contains(label))
                .findFirst().get().getKey();
        runtime.dispatch(route, command, who, who.equals("CONSOLE"), op(who), messages::add);
        if (messages.stream().noneMatch(m -> m.contains(expected))) {
            throw new AssertionError(command + " expected " + expected + " received " + messages);
        }
    }

    void admin(String command) { command("CONSOLE", "perm " + command, "Permissions saved"); }
    public List<String> online() { return new ArrayList<>(positions.keySet()); }
    public List<String> mods() { return new ArrayList<>(); }
    public boolean op(String name) { return name.equals("Boss"); }
    public void log(String message) { messages.add(message); }
    public void tell(String name, String message) { messages.add(name + " " + message); }
    public Position position(String name) { return positions.get(name); }
    public int dimension(String name) { return position(name).dimension; }
    public Position spawn(String name) { return new Position(dimension(name), 100, 70, 100); }
    public int block(int d, int x, int y, int z) { return 0; }
    public boolean setBlock(String plugin, int d, int x, int y, int z, int id, int meta) { return true; }

    public boolean travel(String name, Position at) {
        if (blocked || at.dimension != dimension(name)) return false;
        positions.put(name, at);
        return true;
    }

    public boolean deliver(String name, List<Grant> items) {
        if (full) return false;
        if (items.size() != 3 || items.get(0).id != 50 || items.get(0).count != 16) throw new AssertionError();
        deliveries++;
        if (uncertain) throw new IllegalStateException("Disconnected after credit");
        return true;
    }
}
