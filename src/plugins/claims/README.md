# Chunk claims for a dedicated Beta host

Use a new directory and a copy of the world. Put `lazuria-claims.jar` in `plugins/` before boot.
Start with Java 21 from that directory.

```sh
java -jar server.jar
```

The local test ZIP includes the plugin, a stock protocol profile and the self-service grant.
Join **127.0.0.1:29391** with a Beta 1.7.3 client. Wait for the host's Done line first. The first
start needs access to the pinned libraries and an official game installation or the Mojang download.
Use `stop` to save and exit. With content mods, turn off `allow_vanilla` in `lazuria.toml` and
use matching modded clients.

**Keep the test profile on loopback.** It accepts unverified player names. Anyone able to use the
same name would have the same rights. A public installation needs verified identities. Only run
trusted mods and plugins. They execute in the game JVM.

## Who owns the ground

A claim covers a whole 16 by 16 column in one dimension, at every height. The owner may use and
edit it, subject to other rules including spawn protection. A different operator has no automatic
edit bypass. Claims do not restrict movement, PvP or travel.

| Command | Effect |
| --- | --- |
| `/claimhelp` | Show the available commands. |
| `/claiminfo` or `/rg info` | Check the current owner and chunk. |
| `/claims [page]` or `/rg list [page]` | Page through your claims and see the limit. |
| `/claimmap` | Check 5 by 5 chunks, north up. O means yours, X taken, dot free. |
| `/rg claim` or `/claim` | Claim the chunk the server says you are standing in if it is free. |
| `/rg members` | Show the owner and the list of invited players as the owner. |
| `/rg addmember Alex` or `/rg removemember Alex` | Change the current chunk's membership as the owner. |
| `/rg flag machines deny` or `/rg flag machines inherit` | Tighten or restore the server policy for this chunk as the owner. |
| `/rg remove` or `/unclaim` | Release your own current chunk. |
| `claim 0 -1 32 Alex` | From the console, assign or transfer overworld chunk (-1, 2) to Alex. Supply **block** x and z. |
| `claim 0 -1 32 -` | Release that chunk administratively. |

Aliases for `/rg` are `/region` and `/regions`. Set the following in
`plugins/claims/settings.properties` to match the three-plugin trial.

```properties
max-chunks=16
allow-members=false
```

A missing quota or zero means unlimited. The count spans all dimensions. The quota applies to
self-service only. Membership is off unless explicitly enabled. Members may edit and interact
as players. They cannot share, transfer, release or enable machines on a friend's land by virtue
of that membership. Disabling sharing suspends existing memberships. Assignments through the
administrative command clear members and flags. Older owner-only records are accepted. Back up
before using extended records, which require the new plugin.

For a manual installation, grant player commands in the server's `permissions.properties` before
starting. Operators default to allowed. See the [decision order](../permissions/README.md).

```properties
*.claims.self=true
alex.claims.self=false
```

Only grant `claims.manage` to trusted administrators. It permits reassignment and removal anywhere.
Edit grants with the host stopped. The plugin replaces `plugins/claims/claims.properties` atomically
before acknowledging a change. A write failure leaves the previous owner in effect. Back up that
file with the world. Use a separate server directory for each save. Claims use dimension and chunk
coordinates and will also apply to a replacement world in the same directory.

## Machines and limits

Strict mode refuses automated writes in a claim, including the owner's machines and world updates
such as growth, redstone and fluids. To let machines with a known matching owner act, create the
empty file `plugins/claims/allow-owner-machines` while stopped. Ownership is recorded on a block
entity the host observes the player placing and follows its save data. Existing machines without
an owner have no access. Removing the marker restores strict mode at next start. A local
`deny` overrides that marker. No local flag can relax the global setting.

The host checks block and metadata writes, guest actions, open menus, both halves of a standard
double chest, and inventory lookups and replacements through World during supported actions.
It checks the piston path and filters explosion targets. BuildCraft Factory 3.1.5 in the tested
pack has an additional check before the quarry produces drops. Code that keeps inventory references,
writes fields or arrays directly or produces output before attempting a write needs separate review.
A claim alone cannot guarantee item conservation across all mods, recipes or crashes.

## Source

| | |
| --- | --- |
| Starts at | Claims |
| Uses | `lazuria-plugin-api` |

Run `./server dist` or `server.cmd dist` from the repository to rebuild the trial ZIP.
