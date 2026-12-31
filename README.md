# Lazuria Server

**Unofficial Minecraft project. Neither Mojang nor Microsoft approves, sponsors or operates Lazuria.**

A dedicated host for Minecraft Beta 1.7.3 with chunk claims, homes and player roles.

## Start a server

1. Download [server.jar](https://github.com/lazuria-org/LazuriaServer/releases/download/v0.1.0-preview.2/server.jar)
   from the [experimental release](https://github.com/lazuria-org/LazuriaServer/releases/tag/v0.1.0-preview.2).
   Use Java 21 and a new directory. Keep existing saves separate.
2. Open a terminal in that directory and run `java -jar server.jar`. Wait for Done.
3. Join `127.0.0.1:25565` with a stock Beta 1.7.3 client. Use `/register password password` once
   and `/login password` on return. Use a unique test password. Beta chat is plaintext.
4. Type `stop` in the server console. Edit the generated `server.properties` while stopped.
   Start again with the same command.

The first run creates the player lists, an empty account store, `lazuria.toml`, the three plugins
and a world under `saves/world/`. Keep the folder private, including the installation marker,
accounts and backups. An existing world or missing account store requires manual recovery.
The bundled plugins are installed once. A replacement launcher leaves installed plugins in place.

The [Loader](https://github.com/lazuria-org/LazuriaLoader) runs the official Beta client without a window.
It looks for a local copy or fetches it from Mojang and checks its SHA-256. The first launch also
downloads libraries. Neither the game nor a private modpack is bundled.

Keep the default loopback address for this preview. Do not forward the port. Clearing `server-ip`
opts into automatic VPN selection. Only use a trusted encrypted network. Read the
[host guide](https://github.com/lazuria-org/LazuriaLoader/blob/main/docs/reference/player-auth.md)
before changing network settings. The retired Beta verifier is disabled. Local accounts protect
names but cannot verify game ownership. Only allow players with a paid, genuine copy of Java Edition.
See the [Minecraft EULA](https://www.minecraft.net/eula) and [usage guidelines](https://www.minecraft.net/usage-guidelines).

## Play with mods

Start with the same server.jar. Run `java -jar server.jar init` to prepare a fresh folder
without starting a world. Put ordinary archives in `mods/` and ordered overlays in
`jarmods/` with a root `jarmods.list`. The three bundled plugins stay in `plugins/`.
With the new defaults the host requires a matching Loader client when content mods are present.

Run `modlist` or `exportpack` in the local console. Read the [pack guide](docs/packs.md)
before adding mods, upgrading Preview 1 or sharing a private Prism instance.

## Build from source

Contributors need only this repository and JDK 21. The build works offline.
`dist` writes the single-file host to `target/server/dist/server.jar`.
The scripts below are for building and testing.

| Goal | Linux or WSL | Windows PowerShell |
| --- | --- | --- |
| Compile and test the three plugins | `./server check` | `.\server.cmd check` |
| Check and build all local ZIPs | `./server dist` | `.\server.cmd dist` |
| Inspect the built JARs and ZIPs with Playtest | `./server playtest` | `.\server.cmd playtest` |

Run the commands from the root. The first two also work with `java build/Build.java check` or
`java build/Build.java dist`. Playtest is optional. Install the same runner used by LazuriaLoader
on PATH or set `PLAYTEST` to its executable path. Run `dist` before `playtest`.

## Optional local test profiles

Extract **one** ZIP from `target/server/dist/` into a new directory. Start with Java 21, wait
for Done and join `127.0.0.1:29391` with a stock Beta client. Type `stop` to save and exit.

| ZIP | Contents |
| --- | --- |
| `lazuria-claims-local.zip` | Claims alone, for protection probes |
| `lazuria-native-local.zip` | Claims, Essentials and Permissions with example roles |
| `lazuria-auth-local.zip` | The full suite with [disposable player accounts](src/profiles/local/ACCOUNTS.md) |

Keep these trials on loopback. The first two accept unverified names. The third sends Beta
commands in clear text on loopback. Use disposable credentials. Never extract a trial over a
player installation. The private [friends release](docs/release.md) uses a separate profile.

## Where to contribute

- [LazuriaClaims](src/plugins/claims/README.md) handles chunk ownership, trust and machine policy.
- [LazuriaEssentials](src/plugins/essentials/README.md) handles travel, chat and kit reservations.
- [LazuriaPermissions](src/plugins/permissions/README.md) handles roles, inheritance and grants.
- [Architecture](docs/architecture.md) describes ownership, dependency pins and test boundaries.
- [Compatibility record](docs/reference/native-plugins.md) lists the covered behaviors and limitations.

See [Contributing](CONTRIBUTING.md) and the [MIT license](LICENSE). The upstream installer
contains its third-party notices in `META-INF/NOTICES`.
