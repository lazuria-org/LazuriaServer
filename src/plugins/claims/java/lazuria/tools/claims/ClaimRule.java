package lazuria.tools.claims;

import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import lazuria.multiplayer.plugins.api.ServerPlugin.Cause;
import lazuria.multiplayer.plugins.api.ServerPlugin.Change;

/** One value per chunk. The original owner-only format round-trips without any conversion. */
final class ClaimRule {
    final String owner;
    final Set<String> members;
    final boolean denyMachines;

    private ClaimRule(String owner, Set<String> members, boolean deny) {
        this.owner = owner;
        this.members = Collections.unmodifiableSet(members);
        denyMachines = deny;
    }

    static ClaimRule parse(String text) {
        String[] parts = text.split(":", -1);
        if (!valid(parts[0]) || parts.length != 1 && (parts.length != 3 || !parts[1].matches("deny|inherit"))) {
            throw new IllegalArgumentException("Invalid claim entry");
        }
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if (parts.length == 3 && !parts[2].isEmpty()) {
            for (String name : parts[2].split(",", -1)) {
                if (!valid(name) || parts[0].equalsIgnoreCase(name) || !names.add(name)) {
                    throw new IllegalArgumentException("Invalid claim member");
                }
            }
        }
        return new ClaimRule(parts[0], names, parts.length == 3 && parts[1].equals("deny"));
    }

    static boolean valid(String name) { return name.matches("[a-zA-Z0-9_]{1,16}"); }

    ClaimRule membership(String name, boolean add) {
        Set<String> next = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        next.addAll(members);
        if (add) next.add(name);
        else next.remove(name);
        return new ClaimRule(owner, next, denyMachines);
    }

    ClaimRule machines(boolean deny) { return new ClaimRule(owner, members, deny); }

    String encode() {
        if (!denyMachines && members.isEmpty()) return owner;
        return owner + ":" + (denyMachines ? "deny" : "inherit") + ":" + String.join(",", members);
    }

    boolean allows(Change change, boolean machines, boolean sharing) {
        boolean own = owner.equalsIgnoreCase(change.owner);
        if (change.cause == Cause.MACHINE) return machines && !denyMachines && own;
        if (change.cause != Cause.PLAYER && change.cause != Cause.INTERACTION) return false;
        return own || sharing && members.contains(change.owner);
    }
}
