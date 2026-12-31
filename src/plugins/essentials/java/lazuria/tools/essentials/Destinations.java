package lazuria.tools.essentials;

import java.io.IOException;
import lazuria.multiplayer.plugins.api.ServerPlugin.Context;
import lazuria.multiplayer.plugins.api.ServerPlugin.Position;
import lazuria.multiplayer.plugins.api.ServerPlugin.Sender;

final class Destinations {
    private final Essentials essentials;
    private final Context host;
    private final int limit;
    private final Store points;

    Destinations(Essentials essentials, Context host, int limit) throws IOException {
        this.essentials = essentials;
        this.host = host;
        this.limit = limit;
        points = new Store(host.data().resolve("places.properties"));
        for (String key : points.names("")) decode(points.get(key));
    }

    void register() {
        for (String kind : new String[] {"home", "warp"}) {
            boolean personal = kind.equals("home");
            String use = "essentials." + kind;
            String admin = personal ? use : "essentials.manage";
            host.command("set" + kind, admin, (s, a) -> named(s, a, kind, "set"));
            host.command("del" + kind, admin, (s, a) -> named(s, a, kind, "del"));
            host.command(kind, use, (s, a) -> named(s, a, kind, ""));
            host.command(kind + "s", use, (s, a) -> {
                if ((!personal || Essentials.player(s)) && Essentials.usage(s, a.length == 0, kind + "s")) {
                    Essentials.list(s, personal ? "Homes" : "Warps", points.names(prefix(kind, s)));
                }
            });
        }
        host.command("spawn", "essentials.spawn", (s, a) -> {
            if (!Essentials.player(s) || !Essentials.usage(s, a.length == 0, "spawn")) return;
            String value = points.get("spawn." + host.dimension(s.name()));
            essentials.move(s.name(), value == null ? host.spawn(s.name()) : decode(value), "spawn");
        });
        host.command("setspawn", "essentials.manage", (s, a) -> {
            if (!Essentials.player(s) || !Essentials.usage(s, a.length == 0, "setspawn")) return;
            Position pos = host.position(s.name());
            points.put("spawn." + pos.dimension, encode(pos));
            s.reply("Command spawn saved for dimension " + pos.dimension + ".");
        });
    }

    private static String prefix(String kind, Sender sender) {
        return kind.equals("home") ? "home." + Essentials.key(sender.name()) + "." : "warp.";
    }

    private void named(Sender sender, String[] args, String kind, String action) throws IOException {
        boolean personal = kind.equals("home");
        if ((!action.equals("del") || personal) && !Essentials.player(sender)) return;
        if (!Essentials.usage(sender, personal && args.length == 0 || args.length == 1 && Essentials.label(args[0]),
                action + kind + (personal ? " [name]" : " <name>"))) return;
        String label = args.length == 0 ? "home" : Essentials.key(args[0]);
        String prefix = prefix(kind, sender), key = prefix + label;
        String saved = points.get(key);
        if (action.equals("set")) {
            if (personal && saved == null && points.names(prefix).size() >= limit) {
                sender.reply("Home limit reached (" + limit + ").");
                return;
            }
            points.put(key, encode(host.position(sender.name())));
            sender.reply("Saved " + kind + " " + label + ".");
        } else if (saved == null) {
            sender.reply("Unknown " + kind + " " + label + ".");
        } else if (action.equals("del")) {
            points.put(key, null);
            sender.reply("Removed " + kind + " " + label + ".");
        } else {
            essentials.move(sender.name(), decode(saved), kind + " " + label);
        }
    }

    private static String encode(Position p) { return p.dimension + "," + p.x + "," + p.y + "," + p.z; }

    private static Position decode(String value) {
        String[] parts = value.split(",", -1);
        if (parts.length != 4) throw new IllegalArgumentException("Invalid destination " + value);
        return new Position(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]),
                Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
    }
}
