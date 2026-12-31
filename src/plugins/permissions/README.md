# LazuriaPermissions

| | |
| --- | --- |
| Starts at | Permissions |
| Uses | `multiplayer` |

Install `lazuria-permissions.jar` with the matching dedicated host. It can run alone. A new
manual installation creates a single `member` role with no grants. The [local profile](roles.properties)
starts everyone as `player`. Assign nobody by default to a privileged role on an unverified server.

## Administration

Players can see their own assignments with `/role` and the available roles with `/roles`.
Use the console for the commands below. In game, add a slash. Only a server operator who also
passes `permissions.manage` can use these commands in game. An admin role alone cannot do this.

| Console example | Effect |
| --- | --- |
| `role Alex` | Show effective role names, including the default when unassigned. |
| `perm set Alex admin` | Replace assignments. Vanilla operator status stays unchanged. |
| `perm create builder player` | Create a role that inherits player. The parent list is optional. |
| `perm parents builder player,moderator` | Replace the entire parent list. Use a dash to empty it. |
| `perm role builder essentials.broadcast deny` | Override an inherited permission. |
| `perm set Alex builder,moderator` | Apply both named roles in place of the default. |
| `perm user Alex essentials.kit.starter allow` | Set a personal rule. Use `deny` to block or `clear` to remove it. |
| `perm check Alex claims.self` | Ask the host for the effective decision, including file overrides. |
| `perm show role builder` / `perm show user Alex` | Show direct settings, including parents or assignments. |
| `perm default visitor` | Choose the fallback for all unassigned users. |
| `perm set Alex -` | Clear the role list and fall back to the default. Personal rules remain. |
| `perm delete builder` | Delete an unreferenced role. |
| `perm reload` | Validate and load edits from `plugins/permissions/roles.properties`. |

Changes are saved automatically. Each candidate is validated before replacing the file and live graph.
Missing roles, invalid names and cycles are rejected. A failed reload retains the last working graph.
Repair the file before restarting. Use lower-case keys in the file and comma-separated names without spaces.

## Decision order for a named plugin permission

1. Exact player and node in the host's root `permissions.properties`.
2. Personal rule in this plugin.
3. Assigned roles, then parents one level at a time. A denial wins among roles at equal distance.
4. The host's wildcard player entry for that exact node, then operator status.

Within an individual user or role, the exact node wins, then progressively broader prefixes such
as `essentials.kit.*`, `essentials.*`, then `*`. Unspecified nodes return control to the host.
The server accepts one provider. A provider exception denies the check. Built-in operator commands,
land ownership and machine attribution are separate. This plugin provides no legacy binary API,
world scope, timed promotions or group chat formatting.

See [build and verification](../../../docs/reference/native-plugins.md).
