package lazuria.tools.permissions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;

/** Validate an entire candidate before saving it. Only a validated graph may answer permission checks. */
final class RoleGraph {
    private final Properties data;
    private final Map<String, List<String>> parents = new TreeMap<>();
    private final Map<String, List<String>> players = new HashMap<>();
    private final Set<String> assigned = new HashSet<>();
    boolean assigned(String player) { return assigned.contains(player); }
    private final String base;

    RoleGraph(Properties source) {
        data = new Properties();
        data.putAll(source);
        base = data.getProperty("default", "");
        for (String key : data.stringPropertyNames()) {
            if (key.equals("default")) continue;
            String[] parts = key.split("\\.", 4);
            if (parts.length < 3) throw bad(key);
            String name = parts[1], value = data.getProperty(key);
            boolean role = parts[0].equals("role");
            if (role ? !roleName(name) : !parts[0].equals("user") || !userName(name)) throw bad(key);
            if (!role) assigned.add(name);
            if (parts.length == 4) {
                if (!parts[2].equals("node") || !node(parts[3]) || !value.matches("true|false")) throw bad(key);
            } else if (role && parts[2].equals("parents")) {
                parents.put(name, parse(value, true));
            } else if (!role && parts[2].equals("roles")) {
                players.put(name, parse(value, false));
            } else throw bad(key);
        }
        requireRole(base);
        Set<String> done = new HashSet<>();
        for (String name : parents.keySet()) visit(name, new HashSet<>(), done);
        for (List<String> set : players.values()) for (String role : set) requireRole(role);
        for (String key : data.stringPropertyNames()) {
            if (key.startsWith("role.")) requireRole(key.split("\\.", 3)[1]);
        }
    }

    private static IllegalArgumentException bad(String key) {
        return new IllegalArgumentException("Invalid permission entry " + key);
    }

    static boolean roleName(String name) { return name.matches("[a-z][a-z0-9_-]{0,19}"); }
    static boolean userName(String name) { return name.matches("[a-z0-9_]{1,16}"); }
    static boolean node(String name) {
        return name.length() <= 64 && name.matches("([a-z0-9_-]+\\.)*([a-z0-9_-]+|\\*)");
    }

    private static List<String> parse(String value, boolean empty) {
        List<String> result = new ArrayList<>();
        if (value.isEmpty() && empty) return result;
        for (String role : value.split(",", -1)) {
            if (!roleName(role) || result.contains(role)) throw bad(value);
            result.add(role);
        }
        return result;
    }

    private void requireRole(String role) {
        if (!parents.containsKey(role)) throw new IllegalArgumentException("Unknown role " + role);
    }

    private void visit(String role, Set<String> visiting, Set<String> done) {
        requireRole(role);
        if (done.contains(role)) return;
        if (visiting.size() >= 64 || !visiting.add(role)) throw new IllegalArgumentException("Invalid inheritance at " + role);
        for (String parent : parents.get(role)) visit(parent, visiting, done);
        visiting.remove(role);
        done.add(role);
    }

    Properties copy() {
        Properties next = new Properties();
        next.putAll(data);
        return next;
    }

    boolean contains(String role) { return parents.containsKey(role); }
    String defaultRole() { return base; }
    Set<String> names() { return Collections.unmodifiableSet(parents.keySet()); }
    List<String> roles(String player) { return players.getOrDefault(player, Collections.singletonList(base)); }

    /** Direct user first. Search role levels from nearest to farthest. Denials win ties. */
    Boolean permission(String player, String node) {
        Boolean personal = rule("user." + player + ".node.", node);
        if (personal != null) return personal;
        Set<String> seen = new HashSet<>();
        Set<String> level = new HashSet<>(roles(player));
        while (!level.isEmpty()) {
            Set<String> next = new HashSet<>();
            boolean allowed = false;
            for (String role : level) {
                if (!seen.add(role)) continue;
                Boolean answer = rule("role." + role + ".node.", node);
                if (Boolean.FALSE.equals(answer)) return false;
                if (Boolean.TRUE.equals(answer)) allowed = true;
                next.addAll(parents.get(role));
            }
            if (allowed) return true;
            level = next;
        }
        return null;
    }

    private Boolean rule(String prefix, String node) {
        String value = data.getProperty(prefix + node);
        int end = node.length();
        while (value == null && (end = node.lastIndexOf('.', end - 1)) >= 0) {
            value = data.getProperty(prefix + node.substring(0, end) + ".*");
        }
        if (value == null) value = data.getProperty(prefix + "*");
        return value == null ? null : Boolean.valueOf(value);
    }
}
