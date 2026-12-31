# LazuriaClaims, LazuriaEssentials and LazuriaPermissions

Three independently installable plugins share the dedicated server's public Java contract.
The Java host remains responsible for game state, transport and item checks. This keeps the same
decisions available to modded servers and protocol 14 test guests. None of these builds needs Boron,
a game JAR or a third-party plugin on its compilation classpath.

## Implementation plan and acceptance

| Step | Implemented scope | Evidence |
| --- | --- | --- |
| 1. Establish the feature list | Inventory public commands from six Beta plugin archives. Record where the server already covers an action. | Reference table below |
| 2. Extend [Claims](../../src/plugins/claims/README.md) | Keep owner-only protection, add info, map, list, configurable quota, optional members and a stricter per-chunk machine rule. | Negative coordinates, cross-dimension quota, membership revocation, takeover and persistence tests |
| 3. Extend the [host contract](../architecture.md) | Validate landing and inventory grants in game code. Reject travel and delivery while voting. Add a single optional source of permission decisions. | Protection vote test and protocol guests |
| 4. Build [Essentials](../../src/plugins/essentials/README.md) | Homes, spawn, warps, return travel, consent, kits with durable deadlines, private messages and staff announcements. | Isolation, expiry, consent, failed writes, open menus and restart |
| 5. Build [Permissions](../../src/plugins/permissions/README.md) | Named roles, multiple assignments, inherited grants and denials, defaults, per-user exceptions, queries and reload. | Conflicts, cycles, overrides, revocation and administrative restrictions |
| 6. Package and exercise | Separate artifacts, a local profile, Windows launch, server restart, open chest revocation and the SilverPack quarry regression. | [Automated tests](../../src/test/java/lazuria/multiplayer/plugins/NativePluginTests.java) and [package checks](../../src/playtest/java/lazuria/playtest/PackageSpec.java) |

## Build and use

Use JDK 21. The optional Playtest command also needs the runner on PATH or in `PLAYTEST`.

```sh
./server dist
./server playtest
```

Extract `target/server/dist/lazuria-native-local.zip` into a fresh directory. Run
`java -jar server.jar` there and wait for Done. The first launch requires the pinned libraries
and game installation or access to their downloads. Connect a stock Beta 1.7.3 client to
`127.0.0.1:29391`. Stop with `stop`. **Names are unverified. Keep this test on loopback.**
For authentication, use the separate [player accounts profile](../../src/profiles/local/ACCOUNTS.md). A content pack requires matching modded clients.

The ZIP includes the matching host, three JARs in `plugins/`, a strict claim policy and
[example roles](../../src/plugins/permissions/roles.properties). Upgrade host and plugins together
in a fresh directory with backups. Do not mix this distribution with an older build of the same
version. The base server, bridges, plugins and content mods share a trusted JVM.

| Profile role | Inherits | Added capabilities |
| --- | --- | --- |
| visitor | none | Chat, rules, help requests, position and ping |
| player (default) | visitor | 16 claims, three private homes, warps, spawn, return, requests and a daily starter kit |
| moderator | player | Receive staff messages and broadcast |
| admin | moderator | Manage claims, public warps and command spawn |

Try `perm set Alex moderator`, `perm check Alex essentials.broadcast` and `perm set Alex -` on the
console. Assigning a role never writes `ops.txt`. Only the console or a permitted operator can
edit the role graph. A plugin role does not confer a claim bypass.

## Reference inventory

The [Beta plugin collection](https://archive.org/details/BukkitMCBeta173) supplied the samples.
Counts are top-level labels in each plugin.yml. They exclude aliases, subcommands, generated
commands and behavior discoverable only by running the plugin. This inventory measures surface area.

| Archive | Labels | Native scope | Limits |
| --- | ---: | --- | --- |
| WorldGuard 5.2.2 | 11 | Part of the region family through /region, /rg and /regions. Add chunk quotas, a map and machine policy. | Whole columns only. No polygon selection, overlapping priorities, WorldEdit dependency or general flag engine. |
| Essentials 2.5.6 | 89 | Home, warp, return, kit, request, message and information commands. Some moderation commands already exist on the host. | No economy, jails, mail, spying, global rollback or command parity. |
| EssentialsSpawn 2.5.6 | 2 | /setspawn and /spawn per dimension | No group spawn or death handling. |
| Permissions 2.7.4 | 1 | Role decisions and /perm for native plugins | No legacy API, configuration import or version command compatibility. |
| EssentialsGroupManager 1.0 alpha 5 | 39 | Users, groups, multiple roles, inheritance, explicit denials and validation. | No timed roles, per-world graphs, metadata or promotion ladders. |
| EssentialsGroupBridge 2.7.2 | 0 | A native optional permission source | No binary bridge to GroupManager. |

## Provenance and boundaries

LazuriaClaims extends the repository's existing policy. LazuriaEssentials and LazuriaPermissions
were written against Lazuria's own contract. The feature review read descriptors, configuration
structure and archive entry names. It did not decompile implementations. Earlier separate
LazuriaLoader’s Bukkit compatibility work examined API references and exercised Permissions.
No historical plugin code, resources or example configurations are bundled here.

The quarry test exercises BuildCraft Factory 3.1.5 delivery callbacks, including simultaneous
interest in one target and a later restart. Mods that mutate arrays, hold inventory references
or emit drops before the observed write can need their own integration. Keep the world and plugin
data in one backup. A crash during a kit grant can leave the reservation ahead of player data.
