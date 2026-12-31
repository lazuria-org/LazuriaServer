package lazuria.tools.essentials;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import lazuria.multiplayer.plugins.api.ServerPlugin.Context;
import lazuria.multiplayer.plugins.api.ServerPlugin.Position;
import lazuria.multiplayer.plugins.api.ServerPlugin.Sender;

/** Messages and away state live for the session. No private chat history is written by this plugin. */
final class Community {
    private final Context host;
    private final Map<String, String> reply = new HashMap<>();
    private final Map<String, Set<String>> ignored = new HashMap<>();
    private final Set<String> away = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    Community(Context context) { host = context; }

    void register() throws IOException {
        text("rules", "Ask before building near others. Respect protected land.");
        text("motd", "Welcome! Use /esshelp to see the available commands.");
        host.command("ping", "essentials.info", (s, a) -> s.reply("Pong."));
        host.command("getpos", "essentials.info", (s, a) -> {
            if (!Essentials.player(s)) return;
            Position p = host.position(s.name());
            s.reply("Dimension " + p.dimension + " | X " + p.x + " Y " + p.y + " Z " + p.z);
        });
        host.command("broadcast", "essentials.broadcast", (s, a) -> {
            if (!Essentials.usage(s, a.length > 0, "broadcast <message>")) return;
            for (String player : host.online()) send(player, "[Server] " + String.join(" ", a));
            host.log("Announcement from " + s.name());
            if (s.console()) s.reply("Broadcast sent.");
        });
        host.command("helpop", "essentials.chat", (s, a) -> {
            if (!Essentials.player(s) || !Essentials.usage(s, a.length > 0, "helpop <message>")) return;
            String notice = "[Help] " + s.name() + " | " + String.join(" ", a);
            host.log(notice);
            for (String player : host.online()) if (host.has(player, "essentials.staff")) send(player, notice);
            s.reply("Help request sent.");
        });
        host.command("afk", "essentials.chat", (s, a) -> {
            if (!Essentials.player(s)) return;
            if (!away.remove(s.name())) {
                away.add(s.name());
                s.reply("You are away.");
            } else s.reply("You are back.");
        });
        host.command("ignore", "essentials.chat", (s, a) -> {
            if (!Essentials.player(s) || !Essentials.usage(s, a.length == 1 && a[0].matches("[a-zA-Z0-9_]{1,16}"),
                    "ignore <player>")) return;
            Set<String> entries = ignored.computeIfAbsent(Essentials.key(s.name()), k -> new HashSet<>());
            s.reply(entries.remove(Essentials.key(a[0])) ? "Private messages restored." : ignore(entries, a[0]));
        });
        host.command("msg", "essentials.chat", (s, a) -> {
            if (Essentials.player(s) && Essentials.usage(s, a.length >= 2, "msg <player> <message>")) {
                message(s, a[0], String.join(" ", Arrays.copyOfRange(a, 1, a.length)));
            }
        });
        host.command("r", "essentials.chat", (s, a) -> {
            if (!Essentials.player(s) || !Essentials.usage(s, a.length > 0, "r <message>")) return;
            String target = reply.get(Essentials.key(s.name()));
            if (target == null) s.reply("No conversation this session.");
            else message(s, target, String.join(" ", a));
        });
    }

    private String ignore(Set<String> entries, String name) {
        entries.add(Essentials.key(name));
        return "Private messages muted.";
    }

    private void text(String label, String initial) throws IOException {
        Path file = host.data().resolve(label + ".txt");
        if (Files.notExists(file)) Files.write(file, Arrays.asList(initial), StandardCharsets.UTF_8);
        java.util.List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        for (String line : lines) {
            if (line.length() > 96) throw new IOException("Line longer than 96 characters in " + file);
        }
        host.command(label, "essentials.info", (s, a) -> lines.forEach(s::reply));
    }

    private void message(Sender sender, String target, String body) {
        String from = Essentials.key(sender.name()), to = Essentials.key(target);
        Set<String> blocked = ignored.get(to);
        for (String name : host.online()) {
            if (!name.equalsIgnoreCase(target) || from.equals(to) || blocked != null && blocked.contains(from)) continue;
            send(name, "From " + sender.name() + " | " + body);
            send(sender.name(), "To " + name + " | " + body);
            if (away.contains(name)) sender.reply(name + " is away.");
            reply.put(from, name);
            reply.put(to, sender.name());
            return;
        }
        sender.reply("Recipient unavailable.");
    }

    private void send(String player, String line) {
        for (int i = 0; i < line.length(); i += 96) host.tell(player, line.substring(i, Math.min(line.length(), i + 96)));
    }

    void forget(String name) {
        reply.remove(Essentials.key(name));
        reply.values().removeIf(name::equalsIgnoreCase);
        ignored.remove(Essentials.key(name));
        away.remove(name);
    }
}
