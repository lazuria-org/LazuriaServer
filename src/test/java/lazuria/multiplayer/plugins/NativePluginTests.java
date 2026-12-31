package lazuria.multiplayer.plugins;

import java.nio.file.Files;
import java.util.Arrays;
import lazuria.multiplayer.plugins.api.ServerPlugin;
import lazuria.multiplayer.plugins.api.ServerPlugin.Cause;
import lazuria.multiplayer.plugins.api.ServerPlugin.Change;
import lazuria.multiplayer.plugins.api.ServerPlugin.Position;

public final class NativePluginTests {
    private NativePluginTests() { }
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    private static Change edit(Cause cause, String name) {
        return new Change(cause, name, name, 0, -1, 70, 12, 1, 0, 0);
    }

    public static void testClaimLimitMapAndNoSharingWithoutConsent() throws Exception {
        NativeFixture f = new NativeFixture();
        Files.write(f.claims.resolve("settings.properties"), Arrays.asList("max-chunks=1"));
        f.boot();
        f.command("Alex", "claim", "= Alex");
        f.command("Alex", "claiminfo", "X -16..-1");
        f.command("Alex", "claimmap", "[O]");
        f.positions.put("Eve", f.position("Alex"));
        f.command("Eve", "claimmap", "[X]");
        f.command("Alex", "rg addmember Eve", "disabled");
        check(!f.runtime.allow(edit(Cause.PLAYER, "Eve")));
        f.positions.put("Alex", new Position(-1, -1, 60, 12));
        f.command("Alex", "claim", "limit reached");
        f.command("Alex", "claims", "1/1");
        f.command("Alex", "claims 99", "Last page");
        f.command("CONSOLE", "claim 0 -1 12 -", "= -");
        f.command("Alex", "region claim", "= Alex");
        f.command("Alex", "regions info", "-1,-1,0");
        f.runtime.close();
    }

    public static void testMembersDoNotOwnLandOrMachines() throws Exception {
        NativeFixture f = new NativeFixture();
        Files.write(f.claims.resolve("settings.properties"), Arrays.asList("allow-members=true"));
        Files.createFile(f.claims.resolve("allow-owner-machines"));
        f.boot();
        f.command("Alex", "claim", "= Alex");
        f.command("Alex", "rg addmember Eve", "Added");
        f.command("Alex", "rg flag machines deny", "deny");
        f.boot();
        f.positions.put("Eve", f.position("Alex"));
        check(f.runtime.allow(edit(Cause.PLAYER, "eve")));
        check(f.runtime.allow(edit(Cause.INTERACTION, "Eve")));
        check(!f.runtime.allow(edit(Cause.MACHINE, "Eve")));
        check(!f.runtime.allow(edit(Cause.MACHINE, "Alex")));
        f.command("Eve", "rg addmember Bob", "Only the owner");
        f.command("Eve", "unclaim", "already claimed");
        f.command("Alex", "rg flag machines inherit", "inherit");
        check(f.runtime.allow(edit(Cause.MACHINE, "Alex")));
        f.command("Alex", "rg removemember eve", "Removed");
        check(!f.runtime.allow(edit(Cause.PLAYER, "Eve")));
        f.command("Alex", "rg addmember Bob", "Added");
        f.command("CONSOLE", "claim 0 -1 12 Eve", "= Eve");
        check(!f.runtime.allow(edit(Cause.PLAYER, "Bob")));
        f.runtime.close();
    }

    public static void testHomesWarpsAndReturnPointPersistCorrectly() throws Exception {
        NativeFixture f = new NativeFixture();
        Files.write(f.essentials.resolve("settings.properties"), Arrays.asList("homes-per-player=1"));
        f.boot();
        f.command("Alex", "sethome Base", "Saved");
        f.command("Alex", "sethome second", "limit reached");
        f.command("Eve", "home base", "Unknown");
        f.command("Eve", "setwarp shop", "Permission denied");
        f.command("Boss", "setwarp shop", "Saved");
        f.command("Boss", "setspawn", "saved");
        f.boot();
        f.command("Alex", "warp SHOP", "Arrived");
        check(f.position("Alex").x == 0);
        f.blocked = true;
        f.command("Alex", "home base", "No safe");
        f.blocked = false;
        f.command("Alex", "back", "Arrived");
        check(f.position("Alex").x == -1);
        f.command("Alex", "spawn", "Arrived");
        check(f.position("Alex").x == 0);
        f.command("Alex", "home base", "Arrived");
        check(f.position("Alex").x == -1);
        f.positions.put("Alex", new Position(-1, 44, 72, 0));
        f.command("Alex", "home base", "another dimension");
        f.command("Alex", "delhome base", "Removed");
        f.command("Boss", "delwarp shop", "Removed");
        f.runtime.left("Alex");
        f.command("Alex", "back", "No return");
        f.runtime.close();
    }

    public static void testInvitationsExpireAndOnlyIntendedPlayerMayAccept() throws Exception {
        NativeFixture f = new NativeFixture();
        f.boot();
        f.command("Alex", "tpa Eve", "Request sent");
        f.command("Boss", "tpaccept", "No matching");
        f.command("Eve", "tpaccept Boss", "No matching");
        f.command("Eve", "tpdeny Alex", "declined");
        check(f.position("Alex").x == -1);
        f.command("Alex", "tpa Eve", "Request sent");
        f.timer.seconds += 60;
        f.command("Eve", "tpaccept", "No matching");
        f.command("Alex", "tpa Eve", "Request sent");
        f.runtime.left("Alex");
        f.command("Eve", "tpaccept", "No matching");
        f.command("Eve", "tptoggle", "disabled");
        f.command("Alex", "tpa Eve", "available player");
        f.command("Eve", "tptoggle", "enabled");
        f.command("Alex", "tpahere eve", "Request sent");
        f.command("Eve", "tpaccept alex", "Accepted");
        check(f.position("Eve").x == -1);
        f.command("Eve", "tpaccept", "No matching");
        f.command("Eve", "tpa Boss", "Request sent");
        f.command("Eve", "tpacancel", "cancelled");
        f.command("Boss", "tpaccept", "No matching");
        f.runtime.close();
    }

    public static void testKitReservesBeforeCreditAndRefusesRepeatedDelivery() throws Exception {
        NativeFixture f = new NativeFixture();
        f.boot();
        f.full = true;
        f.command("Alex", "kit starter", "No items");
        f.full = false;
        f.command("Alex", "kit starter", "Received");
        f.command("Alex", "kit starter", "ready in");
        f.boot();
        f.command("Alex", "kit starter", "ready in");
        check(f.deliveries == 1);
        f.timer.seconds += 86400;
        f.uncertain = true;
        f.command("Alex", "kit starter", "Command failed");
        f.uncertain = false;
        f.boot();
        f.command("Alex", "kit starter", "ready in");
        check(f.deliveries == 2);
        f.runtime.close();
    }

    public static void testDiskFailureBlocksCreditAndOwnershipChange() throws Exception {
        NativeFixture f = new NativeFixture();
        f.boot();
        Files.createDirectory(f.essentials.resolve("cooldowns.properties"));
        Files.createDirectory(f.claims.resolve("claims.properties"));
        f.command("Alex", "kit starter", "Command failed");
        f.command("Alex", "claim", "Command failed");
        check(f.deliveries == 0 && f.runtime.allow(edit(Cause.PLAYER, "Eve")));
        f.runtime.close();
    }

    public static void testRoleInheritanceExceptionsCyclesAndDirectOperators() throws Exception {
        NativeFixture f = new NativeFixture();
        f.boot();
        f.command("Alex", "perm create root", "Permission denied");
        f.admin("create builder member");
        f.admin("role builder claims.* deny");
        f.admin("create chief builder");
        f.admin("set Alex chief");
        f.command("Alex", "claim", "Permission denied");
        f.admin("user Alex claims.self allow");
        f.command("Alex", "claim", "= Alex");
        f.admin("user Alex claims.self clear");
        f.admin("role chief claims.self allow");
        f.command("Alex", "unclaim", "= -");
        f.command("CONSOLE", "perm parents member chief", "Rejected");
        f.command("CONSOLE", "perm delete builder", "Rejected");
        f.admin("create frozen");
        f.admin("role frozen claims.self deny");
        f.admin("set Alex chief,frozen");
        f.boot();
        f.command("CONSOLE", "perm check Alex claims.self", "false");
        f.command("Alex", "claim", "Permission denied");
        f.admin("role chief * allow");
        f.command("Alex", "perm default chief", "Permission denied");
        Files.write(f.permissions.resolve("roles.properties"), Arrays.asList("default=bad"));
        f.command("CONSOLE", "perm reload", "Rejected");
        f.command("Alex", "claim", "Permission denied");
        f.runtime.close();
    }

    public static void testOverridesAndRevocationBeforeAcceptance() throws Exception {
        NativeFixture f = new NativeFixture();
        Files.write(f.root.resolve("permissions.properties"), Arrays.asList("alex.claims.self=false"),
                java.nio.file.StandardOpenOption.APPEND);
        f.boot();
        f.admin("role member claims.self allow");
        f.command("Alex", "claim", "Permission denied");
        f.command("Eve", "claim", "= Eve");
        f.admin("user Eve claims.self deny");
        f.command("Eve", "unclaim", "Permission denied");
        f.admin("user Eve claims.self clear");
        f.command("Eve", "unclaim", "= -");
        f.command("Alex", "tpa Eve", "Request sent");
        f.admin("user Alex essentials.tpa deny");
        f.command("Eve", "tpaccept", "unavailable");
        check(f.position("Alex").x == -1);
        f.admin("user Boss permissions.manage deny");
        f.command("Boss", "perm set Alex member", "Permission denied");
        f.runtime.close();
    }

    public static void testNewAssignmentsReserveNamesImmediately() throws Exception {
        NativeFixture f = new NativeFixture();
        f.boot();
        check(!f.runtime.reservesName("Owner"));
        f.admin("set Owner member");
        check(f.runtime.reservesName("OWNER"));
        f.command("CONSOLE", "claim 0 -1 12 Friend", "= Friend");
        check(f.runtime.reservesName("friend"));
        f.runtime.close();
    }

    public static void testChatAndOfflineIsolation() throws Exception {
        NativeFixture f = new NativeFixture();
        f.boot();
        f.command("Alex", "msg eve hello", "Eve From Alex");
        f.command("Eve", "r thanks", "Alex From Eve");
        f.command("Eve", "ignore Alex", "muted");
        f.command("Alex", "msg Eve again", "unavailable");
        f.runtime.left("Eve");
        f.command("Alex", "r later", "No conversation");
        f.runtime.close();
    }

    public static void testActionsAreBlockedDuringProtectionVote() throws Exception {
        NativeFixture f = new NativeFixture();
        f.boot();
        f.runtime.add("probe", f.root, new ServerPlugin() {
            private Context ctx;
            public void enable(Context context) { ctx = context; }
            public boolean allow(Change c) {
                check(!ctx.travel("Alex", f.position("Eve")));
                check(!ctx.deliver("Alex", Arrays.asList(new Grant(1, 1))));
                return true;
            }
        }, null);
        check(f.runtime.allow(edit(Cause.PLAYER, "Alex")));
        f.runtime.close();
    }
}
