package lazuria.tools.essentials;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import lazuria.multiplayer.plugins.api.ServerPlugin;

/** The command layer keeps names and intent. The host owns movement, item checks and slot synchronization. */
public final class Essentials implements ServerPlugin {
    private final Map<String, Position> previous = new HashMap<>();
    private final Clock clock;
    private Context host;
    private Invitations requests;
    private Community community;

    public Essentials() { this(Clock.systemUTC()); }
    public Essentials(Clock clock) { this.clock = clock; }

    public void enable(Context context) throws Exception {
        host = context;
        // Resolve the extended contract at startup before accepting any commands.
        if (!(context instanceof PlayerActions)) throw new IllegalStateException("Update the Lazuria dedicated host");
        Properties config = Store.settings(host.data().resolve("settings.properties"),
                "homes-per-player=3\nrequest-seconds=60\n");
        int homes = Store.number(config.getProperty("homes-per-player", "3"), 1, 100);
        int seconds = Store.number(config.getProperty("request-seconds", "60"), 1, 600);
        new Destinations(this, context, homes).register();
        requests = new Invitations(this, context, seconds, clock);
        requests.register();
        new Kits(context, clock).register();
        community = new Community(context);
        community.register();
        host.command("back", "essentials.back", (sender, args) -> {
            if (!player(sender) || !usage(sender, args.length == 0, "back")) return;
            Position at = previous.get(key(sender.name()));
            if (at == null) sender.reply("No return point this session.");
            else move(sender.name(), at, "return point");
        });
        host.command("esshelp", null, (sender, args) -> {
            sender.reply("LazuriaEssentials | /sethome /home /homes /delhome [name]");
            sender.reply("/spawn /warps /warp <name> /back /kit [name]");
            sender.reply("/tpa /tpahere <player> /tpaccept /tpdeny /tpacancel /tptoggle");
            sender.reply("/msg /r /ignore /afk /helpop /rules /motd /getpos /ping");
            if (sender.has("essentials.manage")) sender.reply("Admin | /setspawn /setwarp <name> /delwarp <name> /broadcast");
        });
    }

    public void left(String name) {
        previous.remove(key(name));
        requests.forget(name);
        community.forget(name);
    }

    static boolean player(Sender sender) {
        if (!sender.console()) return true;
        sender.reply("Run this command as a player.");
        return false;
    }

    static String key(String name) { return name.toLowerCase(Locale.ROOT); }
    static boolean label(String value) { return value.matches("[A-Za-z0-9_-]{1,24}"); }

    static boolean usage(Sender sender, boolean valid, String syntax) {
        if (!valid) sender.reply("Usage: /" + syntax);
        return valid;
    }

    static void list(Sender sender, String label, List<String> names) {
        if (names.isEmpty()) {
            sender.reply(label + " | none");
            return;
        }
        for (int i = 0; i < names.size(); i += 3) {
            sender.reply(label + " | " + String.join(", ", names.subList(i, Math.min(i + 3, names.size()))));
        }
    }

    boolean move(String name, Position at, String label) {
        Position here = host.position(name);
        if (at.dimension != here.dimension) {
            host.tell(name, "Destination is in another dimension.");
            return false;
        }
        if (!host.travel(name, at)) {
            host.tell(name, "No safe landing or player busy. Close menus and dismount first.");
            return false;
        }
        previous.put(key(name), here);
        host.tell(name, "Arrived at " + label + ".");
        return true;
    }
}
