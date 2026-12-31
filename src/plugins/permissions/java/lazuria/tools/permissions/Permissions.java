package lazuria.tools.permissions;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Locale;
import java.util.Properties;
import java.util.TreeSet;
import lazuria.multiplayer.plugins.api.ServerPlugin;

/** Native player and role permissions. Server operator status is owned by ops.txt alone. */
public final class Permissions implements ServerPlugin, ServerPlugin.PermissionSource {
    private Path file;
    private Context host;
    private RoleGraph live;

    public void enable(Context context) throws IOException {
        host = context;
        file = context.data().resolve("roles.properties");
        if (Files.notExists(file)) {
            Properties initial = new Properties();
            initial.setProperty("default", "member");
            initial.setProperty("role.member.parents", "");
            publish(initial);
        } else live = read();
        context.command("perm", null, this::manage);
        context.command("role", null, (s, a) -> {
            if (a.length > 1 || a.length == 1 && !admin(s) || a.length == 0 && s.console()) {
                s.reply("Use /role in game or /role <player> as an operator.");
                return;
            }
            String player = key(a.length == 0 ? s.name() : a[0]);
            if (!RoleGraph.userName(player)) s.reply("Invalid player name.");
            else for (String role : live.roles(player)) s.reply(player + " | role " + role);
        });
        context.command("roles", null, (s, a) -> {
            s.reply("Default role | " + live.defaultRole());
            for (String role : live.names()) s.reply("Role " + role);
        });
        host.log(live.names().size() + " roles loaded");
    }

    private static String key(String name) { return name.toLowerCase(Locale.ROOT); }

    public boolean reservesName(String player) { return live.assigned(key(player)); }

    public Boolean permission(String player, String node) {
        return live.permission(key(player), key(node));
    }

    private static boolean admin(Sender sender) {
        return sender.console() || sender.op() && sender.has("permissions.manage");
    }

    private RoleGraph read() throws IOException {
        Properties next = new Properties();
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            next.load(in);
        }
        return new RoleGraph(next);
    }

    private void publish(Properties next) throws IOException {
        RoleGraph candidate = new RoleGraph(next);
        Path temp = Files.createTempFile(file.getParent(), "roles-", ".tmp");
        try {
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                next.store(writer, "LazuriaPermissions");
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            live = candidate;
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private void manage(Sender sender, String[] arguments) throws IOException {
        if (!admin(sender)) {
            sender.reply("Permission denied.");
            return;
        }
        String[] a = Arrays.stream(arguments).map(Permissions::key).toArray(String[]::new);
        try {
            if (a.length == 1 && a[0].equals("reload")) {
                live = read();
                sender.reply("Permissions reloaded.");
            } else if (a.length == 3 && a[0].equals("check") && RoleGraph.userName(a[1]) && RoleGraph.node(a[2])) {
                sender.reply(a[1] + " " + a[2] + " = " + host.has(a[1], a[2]));
            } else if (a.length == 3 && a[0].equals("show") && a[1].matches("user|role")) {
                String prefix = a[1] + "." + a[2] + ".";
                Properties rules = live.copy();
                sender.reply("Direct settings for " + a[2]);
                for (String k : new TreeSet<>(rules.stringPropertyNames())) {
                    if (k.startsWith(prefix)) sender.reply(k.substring(prefix.length()) + " = " + rules.getProperty(k));
                }
            } else if (a.length >= 2 && change(a)) {
                host.log(sender.name() + " updated " + String.join(" ", a));
                sender.reply("Permissions saved.");
            } else {
                sender.reply("/perm create <role> [parents] | delete <role> | default <role> | reload");
                sender.reply("/perm set <player> <roles|-> | parents <role> <roles|->");
                sender.reply("/perm role|user <name> <node> allow|deny|clear");
                sender.reply("/perm show role|user <name> | check <player> <node>");
            }
        } catch (IllegalArgumentException bad) {
            sender.reply("Rejected. " + shortMessage(bad.getMessage()));
        }
    }

    private static String shortMessage(String message) {
        if (message == null) return "Invalid settings.";
        return message.substring(0, Math.min(80, message.length()));
    }

    private boolean change(String[] a) throws IOException {
        Properties next = live.copy();
        String target = a[1], role = "role." + target + ".";
        if (a[0].equals("create") && (a.length == 2 || a.length == 3)) {
            if (!RoleGraph.roleName(target) || live.contains(target)) throw new IllegalArgumentException("Invalid or existing role.");
            next.setProperty(role + "parents", a.length == 3 ? a[2] : "");
        } else if (a[0].equals("delete") && a.length == 2 && live.contains(target)) {
            next.keySet().removeIf(k -> k.toString().startsWith(role));
        } else if (a[0].equals("parents") && a.length == 3 && live.contains(target)) {
            next.setProperty(role + "parents", a[2].equals("-") ? "" : a[2]);
        } else if (a[0].equals("set") && a.length == 3 && RoleGraph.userName(target)) {
            String k = "user." + target + ".roles";
            if (a[2].equals("-")) next.remove(k);
            else next.setProperty(k, a[2]);
        } else if (a[0].equals("default") && a.length == 2) {
            next.setProperty("default", target);
        } else if (a.length == 4 && a[0].matches("role|user") && RoleGraph.node(a[2])
                && a[3].matches("allow|deny|clear")) {
            if (a[0].equals("role") ? !live.contains(target) : !RoleGraph.userName(target)) {
                throw new IllegalArgumentException("Unknown role or invalid player.");
            }
            String k = a[0] + "." + target + ".node." + a[2];
            if (a[3].equals("clear")) next.remove(k);
            else next.setProperty(k, Boolean.toString(a[3].equals("allow")));
        } else return false;
        publish(next);
        return true;
    }
}
