package lazuria.tools.essentials;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import lazuria.multiplayer.plugins.api.ServerPlugin.Context;
import lazuria.multiplayer.plugins.api.ServerPlugin.Sender;

/** One outstanding request per sender and per recipient. Consume it before moving either guest. */
final class Invitations {
    private static final String NODE = "essentials.tpa";
    private final java.util.Set<String> disabled = new java.util.HashSet<>();
    private static final class Request {
        final String from, to;
        final long until;
        final boolean here;
        Request(String from, String to, long until, boolean here) {
            this.here = here;
            this.from = from;
            this.to = to;
            this.until = until;
        }
    }

    private final Map<String, Request> inbox = new HashMap<>();
    private final Essentials essentials;
    private final Context host;
    private final Clock clock;
    private final int lifetime;

    Invitations(Essentials essentials, Context host, int lifetime, Clock clock) {
        this.essentials = essentials;
        this.host = host;
        this.lifetime = lifetime;
        this.clock = clock;
    }

    void register() {
        host.command("tpa", NODE, (s, a) -> invite(s, a, false));
        host.command("tpahere", NODE, (s, a) -> invite(s, a, true));
        host.command("tptoggle", NODE, (s, a) -> {
            if (!Essentials.player(s) || !Essentials.usage(s, a.length == 0, "tptoggle")) return;
            String name = Essentials.key(s.name());
            boolean on = disabled.remove(name);
            if (!on) {
                disabled.add(name);
                inbox.remove(name);
            }
            s.reply("Incoming requests " + (on ? "enabled." : "disabled."));
        });
        host.command("tpaccept", NODE, (s, a) -> answer(s, a, true));
        host.command("tpdeny", NODE, (s, a) -> answer(s, a, false));
        host.command("tpacancel", NODE, (s, a) -> {
            if (!Essentials.player(s) || !Essentials.usage(s, a.length == 0, "tpacancel")) return;
            expire();
            Request pending = outgoing(s.name());
            if (pending == null) s.reply("No outgoing request.");
            else {
                inbox.remove(Essentials.key(pending.to));
                host.tell(pending.to, pending.from + " cancelled the request.");
                s.reply("Request cancelled.");
            }
        });
    }

    private String online(String wanted) {
        for (String name : host.online()) if (name.equalsIgnoreCase(wanted)) return name;
        return null;
    }

    private void expire() {
        long now = clock.instant().getEpochSecond();
        inbox.values().removeIf(r -> r.until <= now);
    }

    private Request outgoing(String sender) {
        for (Request r : inbox.values()) if (r.from.equalsIgnoreCase(sender)) return r;
        return null;
    }

    private void invite(Sender sender, String[] args, boolean here) {
        if (!Essentials.player(sender) || !Essentials.usage(sender, args.length == 1, here ? "tpahere <player>" : "tpa <player>")) return;
        expire();
        String from = sender.name(), to = online(args[0]);
        if (to == null || disabled.contains(Essentials.key(to)) || from.equalsIgnoreCase(to) || !host.has(to, NODE)) {
            sender.reply("Choose another available player.");
        } else if (host.dimension(from) != host.dimension(to)) {
            sender.reply("Player is in another dimension.");
        } else if (outgoing(from) != null || inbox.containsKey(Essentials.key(to))) {
            sender.reply("A request is already pending.");
        } else {
            inbox.put(Essentials.key(to), new Request(from, to, clock.instant().getEpochSecond() + lifetime, here));
            host.tell(to, from + (here ? " invites you to them." : " wants to visit you.")
                    + " /tpaccept " + from + " or /tpdeny within " + lifetime + "s.");
            sender.reply("Request sent to " + to + ".");
        }
    }

    private void answer(Sender sender, String[] args, boolean accept) {
        if (!Essentials.player(sender) || !Essentials.usage(sender, args.length <= 1,
                (accept ? "tpaccept" : "tpdeny") + " [player]")) return;
        expire();
        String key = Essentials.key(sender.name());
        Request r = inbox.get(key);
        if (r == null || args.length == 1 && !args[0].equalsIgnoreCase(r.from)) {
            sender.reply("No matching request.");
            return;
        }
        inbox.remove(key);
        if (online(r.from) == null || !host.has(r.from, NODE)) {
            sender.reply("Requester unavailable.");
        } else if (!accept) {
            host.tell(r.from, r.to + " declined your request.");
            sender.reply("Request declined.");
        } else {
            String visitor = r.here ? r.to : r.from;
            String destination = r.here ? r.from : r.to;
            boolean arrived = essentials.move(visitor, host.position(destination), destination);
            if (r.here) host.tell(r.from, r.to + (arrived ? " accepted." : " could not travel."));
            sender.reply(arrived ? "Accepted " + r.from + "." : "Teleport refused.");
        }
    }

    void forget(String name) {
        disabled.remove(Essentials.key(name));
        inbox.values().removeIf(r -> r.from.equalsIgnoreCase(name) || r.to.equalsIgnoreCase(name));
    }
}
