# LazuriaEssentials

| | |
| --- | --- |
| Starts at | Essentials |
| Uses | `multiplayer` |

Install `lazuria-essentials.jar` on the matching dedicated host. Data lives in
`plugins/essentials/`. With a manual install, grant the following nodes to players using
the root permission file or a provider. For example, `*.essentials.home=true` in
`permissions.properties` enables home commands for all guests without a more specific rule.
Use `/esshelp` for a command summary.

| Node after `essentials.` | Commands and limits |
| --- | --- |
| `home` | `/sethome [name]`, `/home [name]`, `/delhome [name]`, `/homes`. Private to the player. The default name is home. |
| `warp` | `/warps`, `/warp <name>`. Public destinations. |
| `spawn` | `/spawn`. Uses the configured point for this dimension or attempts the world spawn. |
| `manage` | `/setwarp <name>`, `/delwarp <name>`, `/setspawn`. This affects the plugin command only. |
| `back` | `/back` returns to the last location before a successful plugin move in this session. |
| `tpa` | `/tpa <player>` asks to visit. `/tpahere <player>` invites. Use `/tpaccept`, `/tpdeny`, `/tpacancel` or `/tptoggle`. |
| `kit` | `/kit` lists kits. `/kit starter` also requires `essentials.kit.starter`. |
| `chat` | `/msg <player> <text>`, `/r <text>`, `/ignore <player>`, `/afk`, `/helpop <text>`. Ignore covers native private messages only. |
| `staff` | Receive help requests. |
| `broadcast` | `/broadcast <text>` sends an announcement. |
| `info` | `/rules`, `/motd`, `/getpos`, `/ping`. |

The host checks the landing column at use time. Only the current dimension is supported.
Choose a solid floor with two air blocks above. Close open menus, clear the cursor and dismount.
For the default overworld spawn, the host also checks the surface within four blocks if the
nominal height is unusable. User-defined points never move to a neighboring location.
A blocked or unsafe point is refused. Set a suitable destination with `/setspawn` if necessary.
Names use 1 to 24 ASCII letters, digits, underscores or dashes. Requests, reply targets,
ignore settings, away state and return points expire on disconnect.

## Files and kit delivery

Stop the host before editing files. Back up the whole plugin directory with the world.
`settings.properties` defaults to `homes-per-player=3` and `request-seconds=60`.
Allowed ranges are 1 to 100 homes and 1 to 600 seconds. `places.properties` holds homes,
warps and spawn points. Edit `motd.txt` and `rules.txt` for player information.

In `kits.properties` a key maps to cooldown seconds and one or more item stacks.

```properties
starter=86400 50x16 297x1 270x1
```

This gives 16 torches, one bread and one wooden pickaxe per day. The host validates every stack
and needs one empty main inventory slot per stack. No merging, world drops or partial payments.
Use a cooldown of 1 to 31536000 seconds and at most 36 stacks. Grant both kit nodes.

The plugin saves the deadline in `cooldowns.properties` before handing out items. A failed
reservation yields nothing. A definite refusal restores the previous deadline if the disk permits.
A crash after reservation may consume a cooldown without saving the items. Back up both stores
together. Restoring just one file can break consistency.

See [build and verification](../../../docs/reference/native-plugins.md).
