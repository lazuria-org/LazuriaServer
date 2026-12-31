package lazuria.tools.essentials;

import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import lazuria.multiplayer.plugins.api.ServerPlugin.Context;
import lazuria.multiplayer.plugins.api.ServerPlugin.Grant;
import lazuria.multiplayer.plugins.api.ServerPlugin.Sender;

/** Reserve the cooldown on disk before crediting inventory. Refund only a confirmed zero-item delivery. */
final class Kits {
    private static final String NODE = "essentials.kit";
    private final Context host;
    private final Clock clock;
    private final Store deadlines;
    private final Map<String, Kit> kits = new TreeMap<>();

    Kits(Context context, Clock clock) throws IOException {
        host = context;
        this.clock = clock;
        deadlines = new Store(host.data().resolve("cooldowns.properties"));
        for (String key : deadlines.names("")) Long.parseLong(deadlines.get(key));
        Properties config = Store.settings(host.data().resolve("kits.properties"),
                "# name=seconds itemIdxcount itemIdxcount ...\nstarter=86400 50x16 297x1 270x1\n");
        for (String name : config.stringPropertyNames()) {
            if (!Essentials.label(name) || !name.equals(Essentials.key(name))) {
                throw new IllegalArgumentException("Kit names must be lowercase labels: " + name);
            }
            kits.put(name, new Kit(config.getProperty(name)));
        }
    }

    void register() { host.command("kit", NODE, this::claim); }

    private void claim(Sender sender, String[] args) throws IOException {
        if (!Essentials.player(sender) || !Essentials.usage(sender, args.length <= 1, "kit [name]")) return;
        if (args.length == 0) {
            List<String> visible = new ArrayList<>();
            for (String name : kits.keySet()) if (sender.has(NODE + "." + name)) visible.add(name);
            Essentials.list(sender, "Kits", visible);
            return;
        }
        String name = Essentials.key(args[0]);
        Kit kit = kits.get(name);
        if (kit == null || !sender.has(NODE + "." + name)) {
            sender.reply("Kit unavailable.");
            return;
        }
        String key = Essentials.key(sender.name()) + "." + name;
        String before = deadlines.get(key);
        long now = clock.instant().getEpochSecond();
        long due = before == null ? 0 : Long.parseLong(before);
        if (now < due) {
            sender.reply("Kit ready in " + (due - now) + "s.");
            return;
        }
        deadlines.put(key, Long.toString(now + kit.seconds));
        if (!host.deliver(sender.name(), kit.items)) {
            deadlines.put(key, before);
            sender.reply("No items delivered. Check free slots and close menus.");
            return;
        }
        sender.reply("Received kit " + name + ".");
        host.log("Delivered " + name + " to " + sender.name());
    }

    private static final class Kit {
        final int seconds;
        final List<Grant> items = new ArrayList<>();
        Kit(String definition) {
            String[] fields = definition.trim().split("\\s+");
            if (fields.length < 2 || fields.length > 37) throw new IllegalArgumentException("Expected 1 to 36 stacks");
            seconds = Store.number(fields[0], 1, 31536000);
            for (int i = 1; i < fields.length; i++) {
                String[] pair = fields[i].split("x", -1);
                if (pair.length != 2) throw new IllegalArgumentException("Expected itemIdxcount");
                items.add(new Grant(Integer.parseInt(pair[0]), Integer.parseInt(pair[1])));
            }
        }
    }
}
