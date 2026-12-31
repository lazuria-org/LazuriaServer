package lazuria.multiplayer.plugins;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lazuria.multiplayer.plugins.api.ServerPlugin;
import lazuria.multiplayer.plugins.api.ServerPlugin.Cause;
import lazuria.multiplayer.plugins.api.ServerPlugin.Change;
import lazuria.tools.claims.Claims;

public final class PluginTests {
    private PluginTests() { }

    private static final class Game implements ServerPlugin.Access {
        final List<String> log = new ArrayList<>();
        public List<String> online() { return Collections.emptyList(); }
        public void tell(String player, String text) { log.add(text); }
        public boolean op(String player) { return false; }
        public ServerPlugin.Position position(String player) { return new ServerPlugin.Position(0, -3, 80, 4); }
        public int dimension(String player) { return 0; }
        public int block(int dim, int x, int y, int z) { return 1; }
        public boolean setBlock(String owner, int dim, int x, int y, int z, int block, int meta) { return true; }
        public List<String> mods() { return Collections.emptyList(); }
        public void log(String text) { log.add(text); }
    }

    private static void expect(boolean ok) { if (!ok) throw new AssertionError(); }

    private static Change edit(Cause cause, String owner, int dim, int x) {
        return new Change(cause, "tile", owner, dim, x, 64, 0, 1, 0, 0);
    }

    public static void testClaimSurvivesRestartAndDefaultsToOwnerOnly() throws Exception {
        Path dir = Files.createTempDirectory("claims");
        Game game = new Game();
        PluginRuntime runtime = new PluginRuntime(game);
        runtime.add("claims", dir, new Claims(), null);
        runtime.dispatch("plugin:claims", "claim 0 -1 0 Alex", "Eve", false, false, game::log);
        expect(game.log.contains("Permission denied."));
        expect(runtime.allow(edit(Cause.PLAYER, "Eve", 0, -1)));
        runtime.dispatch("plugin:claims", "claim 0 -1 0 Alex", "CONSOLE", true, true, game::log);
        runtime.close();
        runtime = new PluginRuntime(game);
        runtime.add("claims", dir, new Claims(), null);
        for (Cause cause : Cause.values()) {
            expect(!runtime.allow(edit(cause, "Eve", 0, -1)));
            expect(runtime.allow(edit(cause, "Eve", -1, -1)));
            expect(runtime.allow(edit(cause, "Eve", 0, 0)));
            expect(runtime.allow(edit(cause, "Eve", 0, -17)));
        }
        expect(runtime.allow(edit(Cause.PLAYER, "Alex", 0, -16)));
        expect(runtime.allow(edit(Cause.INTERACTION, "alex", 0, -1)));
        expect(!runtime.allow(edit(Cause.MACHINE, "Alex", 0, -1)));
        runtime.close();
        Files.createFile(dir.resolve("allow-owner-machines"));
        runtime = new PluginRuntime(game);
        runtime.add("claims", dir, new Claims(), null);
        expect(runtime.allow(edit(Cause.MACHINE, "Alex", 0, -1)));
        expect(!runtime.allow(edit(Cause.MACHINE, "", 0, -1)));
        expect(!runtime.allow(edit(Cause.MACHINE, "Eve", 0, -1)));
        runtime.dispatch("plugin:claims", "claim 0 -16 0 -", "CONSOLE", true, true, game::log);
        expect(runtime.allow(edit(Cause.MACHINE, "", 0, -1)));
        runtime.close();
    }

    public static void testSelfServiceUsesServerLocationAndCannotTakeOver() throws Exception {
        Path root = Files.createTempDirectory("claimtest");
        Game game = new Game();
        Files.write(root.resolve("permissions.properties"), java.util.Arrays.asList("*.claims.self=true",
                "noself.claims.self=false"));
        PluginRuntime runtime = new PluginRuntime(game);
        runtime.start(root, false);
        runtime.add("claims", Files.createDirectory(root.resolve("plugins/claims")), new Claims(), null);
        String id = "plugin:claims";
        Change other = edit(Cause.PLAYER, "Eve", 0, -16);
        runtime.dispatch(id, "claim", "NoSelf", false, false, game::log);
        expect(runtime.allow(other));
        runtime.dispatch(id, "claim", "Alex", false, false, game::log);
        expect(!runtime.allow(other));
        for (String command : new String[] {"claim", "unclaim", "claim 0 -16 0 Eve", "claim 0 -16 0 -"}) {
            runtime.dispatch(id, command, "Eve", false, false, game::log);
            expect(!runtime.allow(other));
            expect(runtime.allow(edit(Cause.PLAYER, "Alex", 0, -1)));
        }
        runtime.dispatch(id, "unclaim", "Alex", false, false, game::log);
        expect(runtime.allow(other));
        runtime.close();
    }
}
