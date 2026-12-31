package lazuria.tools.claims;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import lazuria.multiplayer.plugins.api.ServerPlugin.Context;
import lazuria.multiplayer.plugins.api.ServerPlugin.Position;
import lazuria.multiplayer.plugins.api.ServerPlugin.Sender;

/** Read-only views. All coordinates come from the host unless an operator is assigning a claim. */
final class ClaimViews {
    private static final int PAGE = 6;
    private final Context context;
    private final Map<String, ClaimRule> claims;
    private final int limit;

    ClaimViews(Context context, Map<String, ClaimRule> claims, int limit) {
        this.context = context;
        this.claims = claims;
        this.limit = limit;
    }

    void register() {
        context.command("claims", "claims.self", this::list);
        context.command("claiminfo", "claims.self", (s, a) -> {
            if (!inGame(s, a, "claiminfo")) return;
            info(s);
        });
        context.command("claimmap", "claims.self", (s, a) -> {
            if (!inGame(s, a, "claimmap")) return;
            Position pos = context.position(s.name());
            int x = pos.x >> 4, z = pos.z >> 4;
            s.reply("North up | O yours | X taken | . free | [] here");
            for (int row = -2; row <= 2; row++) {
                StringBuilder line = new StringBuilder();
                for (int col = -2; col <= 2; col++) {
                    ClaimRule rule = claims.get(pos.dimension + "," + (x + col) + "," + (z + row));
                    String mark = rule == null ? "." : rule.owner.equalsIgnoreCase(s.name()) ? "O" : "X";
                    line.append(row == 0 && col == 0 ? "[" + mark + "]" : " " + mark + " ");
                }
                s.reply(line.toString());
            }
        });
        context.command("claimhelp", null, (s, a) -> {
            s.reply("LazuriaClaims | /claim /unclaim /claims [page] /claiminfo /claimmap");
            s.reply("/rg info|list|members | /rg addmember|removemember <name> | /rg flag machines deny|inherit");
            if (s.has("claims.manage")) s.reply("Admin | claim <dimension> <block-x> <block-z> <player|->");
        });
    }

    private static boolean inGame(Sender sender, String[] args, String label) {
        if (!sender.console() && args.length == 0) return true;
        sender.reply("Use /" + label + " in game.");
        return false;
    }

    void info(Sender s) {
        Position pos = context.position(s.name());
        int x = pos.x >> 4, z = pos.z >> 4;
        String key = pos.dimension + "," + x + "," + z;
        ClaimRule rule = claims.get(key);
        s.reply("Chunk " + key + " | " + (rule == null ? "Unclaimed" : rule.owner));
        s.reply("X " + (x * 16) + ".." + (x * 16 + 15) + " | Z " + (z * 16) + ".." + (z * 16 + 15));
        if (rule != null) s.reply("Machines | " + (rule.denyMachines ? "deny" : "inherit"));
    }

    void list(Sender sender, String[] args) {
        if (sender.console() || args.length > 1 || args.length == 1 && !args[0].matches("[1-9][0-9]{0,6}")) {
            sender.reply("Use /claims [page] in game.");
            return;
        }
        List<String> owned = new ArrayList<>();
        for (String key : claims.keySet()) {
            if (sender.name().equalsIgnoreCase(claims.get(key).owner)) owned.add(key);
        }
        Collections.sort(owned);
        int page = args.length == 0 ? 1 : Integer.parseInt(args[0]);
        int pages = Math.max(1, (owned.size() + PAGE - 1) / PAGE);
        if (page > pages) {
            sender.reply("Last page is " + pages + ".");
            return;
        }
        sender.reply("Claims " + owned.size() + (limit == 0 ? "" : "/" + limit) + " | dim,chunkX,chunkZ | page "
                + page + "/" + pages);
        for (int i = (page - 1) * PAGE; i < Math.min(page * PAGE, owned.size()); i++) sender.reply(owned.get(i));
    }
}
