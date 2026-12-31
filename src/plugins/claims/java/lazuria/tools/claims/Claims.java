package lazuria.tools.claims;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import lazuria.multiplayer.plugins.api.ServerPlugin;

/** One owner per dimension and chunk. Traditional Beta identities are only as reliable as login. */
public final class Claims implements ServerPlugin {
    private final Map<Integer, Map<Long, ClaimRule>> owners = new HashMap<>();
    private final Map<String, ClaimRule> index = new HashMap<>();
    private final java.util.Set<String> reserved = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    public boolean reservesName(String player) { return reserved.contains(player); }

    private final Properties saved = new Properties();
    private Path file;
    private boolean machines, sharing;
    private int limit;

    public void enable(Context context) throws Exception {
        Path config = context.data().resolve("settings.properties");
        if (Files.exists(config)) {
            Properties settings = new Properties();
            try (Reader in = Files.newBufferedReader(config, StandardCharsets.UTF_8)) {
                settings.load(in);
            }
            sharing = settings.getProperty("allow-members", "false").trim().equalsIgnoreCase("true");
            limit = Integer.parseInt(settings.getProperty("max-chunks", "0").trim());
            if (limit < 0) throw new IllegalArgumentException("Negative claim quota");
        }
        machines = Files.isRegularFile(context.data().resolve("allow-owner-machines"));
        file = context.data().resolve("claims.properties");
        if (Files.exists(file)) {
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                saved.load(in);
            }
            for (String key : saved.stringPropertyNames()) {
                String[] fields = key.split(",", -1);
                if (fields.length != 3) throw new IllegalArgumentException("Bad claim " + key);
                int dim = Integer.parseInt(fields[0]), cx = Integer.parseInt(fields[1]), cz = Integer.parseInt(fields[2]);
                String player = saved.getProperty(key);
                if (!key.equals(dim + "," + cx + "," + cz)) throw new IllegalArgumentException(key);
                put(dim, cx, cz, ClaimRule.parse(player));
            }
        }
        context.command("claim", null, (sender, args) -> {
            if (args.length == 0 && !sender.console()) current(context, sender, false);
            else if (sender.has("claims.manage")) manage(sender, args);
            else sender.reply("Permission denied.");
        });
        context.command("unclaim", "claims.self", (sender, args) -> {
            if (sender.console() || args.length != 0) sender.reply("Use /unclaim in game without arguments.");
            else current(context, sender, true);
        });
        ClaimViews views = new ClaimViews(context, index, limit);
        views.register();
        for (String label : new String[] {"rg", "region", "regions"}) {
            context.command(label, "claims.self", (s, args) -> region(context, views, s, args));
        }
        context.log(saved.size() + " protected chunks");
    }

    private void region(Context context, ClaimViews views, Sender sender, String[] args) throws Exception {
        if (sender.console()) {
            sender.reply("Use claim <dimension> <block-x> <block-z> <player|-> from the console.");
            return;
        }
        String action = args.length == 0 ? "info" : args[0].toLowerCase(java.util.Locale.ROOT);
        if (action.equals("list")) {
            views.list(sender, java.util.Arrays.copyOfRange(args, 1, args.length));
            return;
        }
        if (action.equals("info") && args.length <= 1) {
            views.info(sender);
            return;
        }
        if (args.length == 1 && (action.equals("claim") || action.equals("remove"))) {
            current(context, sender, action.equals("remove"));
            return;
        }
        Position at = context.position(sender.name());
        int cx = at.x >> 4, cz = at.z >> 4;
        ClaimRule rule = index.get(at.dimension + "," + cx + "," + cz);
        if (rule == null || !rule.owner.equalsIgnoreCase(sender.name())) {
            sender.reply("Only the owner can manage this chunk.");
            return;
        }
        if (action.equals("members") && args.length == 1) {
            sender.reply("Owner " + rule.owner + " | Members " + rule.members.size()
                    + (sharing ? "" : " (sharing disabled)"));
            for (String member : rule.members) sender.reply(member);
        } else if (args.length == 2 && (action.equals("addmember") || action.equals("removemember"))) {
            boolean add = action.equals("addmember");
            if (add && !sharing) sender.reply("Member access is disabled by the server.");
            else if (!ClaimRule.valid(args[1]) || args[1].equalsIgnoreCase(rule.owner)) sender.reply("Invalid member.");
            else if (rule.members.contains(args[1]) == add) sender.reply("Membership unchanged.");
            else {
                persist(at.dimension, cx, cz, rule.membership(args[1], add));
                sender.reply((add ? "Added " : "Removed ") + args[1] + ".");
            }
        } else if (args.length == 3 && action.equals("flag") && args[1].equals("machines")
                && args[2].matches("inherit|deny")) {
            persist(at.dimension, cx, cz, rule.machines(args[2].equals("deny")));
            sender.reply("Owner machines | " + args[2] + " | server " + (machines ? "allowed" : "disabled"));
        } else {
            sender.reply("Use /rg info|list|members|addmember|removemember|flag or /claimhelp.");
        }
    }

    private void current(Context context, Sender sender, boolean remove) throws Exception {
        if (!sender.has("claims.self") || !ClaimRule.valid(sender.name())) {
            sender.reply("Permission denied.");
            return;
        }
        Position at = context.position(sender.name());
        int cx = at.x >> 4, cz = at.z >> 4;
        ClaimRule rule = index.get(at.dimension + "," + cx + "," + cz);
        String owner = rule == null ? null : rule.owner;
        if (owner != null && !owner.equalsIgnoreCase(sender.name())) {
            sender.reply("Chunk already claimed by " + owner + ".");
        } else if (remove == (owner == null)) {
            sender.reply(remove ? "Chunk is unclaimed." : "You already own this chunk.");
        } else if (!remove && limit > 0 && index.values().stream()
                .filter(entry -> sender.name().equalsIgnoreCase(entry.owner)).count() >= limit) {
            sender.reply("Claim limit reached (" + limit + "). Release a chunk first.");
        } else {
            store(sender, at.dimension, cx, cz, remove ? "-" : sender.name());
        }
    }

    private void manage(Sender sender, String[] args) throws Exception {
        if (args.length != 4 || !args[3].equals("-") && !ClaimRule.valid(args[3])) {
            sender.reply("Usage: claim <dimension> <block-x> <block-z> <player|->");
            return;
        }
        try {
            store(sender, Integer.parseInt(args[0]), Integer.parseInt(args[1]) >> 4,
                    Integer.parseInt(args[2]) >> 4, args[3]);
        } catch (NumberFormatException invalid) {
            sender.reply("Dimension and block coordinates must be integers.");
        }
    }

    private void store(Sender sender, int dim, int cx, int cz, String player) throws Exception {
        persist(dim, cx, cz, player.equals("-") ? null : ClaimRule.parse(player));
        sender.reply("Claim " + dim + "," + cx + "," + cz + " = " + player);
    }

    private void persist(int dim, int cx, int cz, ClaimRule rule) throws Exception {
        String key = dim + "," + cx + "," + cz;
        Properties next = new Properties();
        next.putAll(saved);
        if (rule == null) next.remove(key);
        else next.setProperty(key, rule.encode());
        Path temp = file.resolveSibling("claims.properties.tmp");
        try (Writer out = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
            next.store(out, "dimension,chunkX,chunkZ=owner");
        }
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        saved.clear();
        saved.putAll(next);
        put(dim, cx, cz, rule);
    }

    private static long key(int cx, int cz) { return (long) cx << 32 | (cz & 0xffffffffL); }

    private void put(int dim, int cx, int cz, ClaimRule rule) {
        Map<Long, ClaimRule> chunks = owners.computeIfAbsent(dim, ignored -> new HashMap<>());
        String key = dim + "," + cx + "," + cz;
        if (rule == null) {
            chunks.remove(key(cx, cz));
            index.remove(key);
            if (chunks.isEmpty()) owners.remove(dim);
        } else {
            reserved.add(rule.owner);
            reserved.addAll(rule.members);
            chunks.put(key(cx, cz), rule);
            index.put(key, rule);
        }
    }

    public boolean allow(Change change) {
        Map<Long, ClaimRule> chunks = owners.get(change.dimension);
        if (chunks == null) return true;
        ClaimRule rule = chunks.get(key(change.x >> 4, change.z >> 4));
        return rule == null || rule.allows(change, machines, sharing);
    }
}
