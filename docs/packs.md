# Mods and private playtests

Use Java 21, a new folder and a disposable world. Run `java -jar server.jar init` there to
install the three plugins and prepare configuration without starting a game or downloading
dependencies. Starting with `java -jar server.jar` does that automatically, then launches the
host. Stop the server before changing the pack. Never remove mods from a save you care about.

```text
server.jar
server.properties
lazuria.toml
mods/
  example.jar
jarmods/
  base.zip
  patch.jar
jarmods.list
plugins/
  lazuria-claims.jar
  lazuria-essentials.jar
  lazuria-permissions.jar
```

A JAR or ZIP is a container. A jar mod replaces classes or resources in the game. Follow the
pack author's order. The example above uses this UTF-8 `jarmods.list` at the server root.

```text
jarmods/base.zip
jarmods/patch.jar
```

Later entries take precedence. Use one path per line and no duplicates. The launcher checks
for missing and unlisted overlays. Use regular files directly under the two folders. With no
explicit order, leave `jarmods/` empty and omit the list so the Loader can discover supported
overlays in `mods/`. A list, even an empty one, overrides discovery. Install only trusted code.
Plugins here use the native API. Support for arbitrary Bukkit plugins or modern Fabric mods
is outside this preview.

## Joining

Fresh hosts set `allow_vanilla = "auto"` under `[host]` in `lazuria.toml`. A stock Beta
client can join with the three plugins, standard IDs and only the Loader and optional Boron.
Extra archives or extended IDs require a matching modded client. Check the startup message.
`true` requires a stock-compatible setup and `false` always requires the Loader. For Preview 1, stop the host and make a full backup.
Work on a copy. Replace server.jar and move the generated
`mods/lazuria-loader-b1.7.3-client-0.1.0.jar` outside that copy. The launcher installs the
matching Loader at startup and refuses to overwrite a different build. Settings are preserved.
Opt into `"auto"` explicitly if the file still says `true`. Check new packs in fresh worlds.

## Local console and offline commands

- `modlist` shows archives on disk in load-list order followed by ordinary filenames.
  Versions are best effort from Fabric metadata or JAR manifests. Unknown versions, duplicate
  Fabric IDs and unreadable files are worth checking. The last resolver report can be stale
  after edits. Restart to resolve again. Archive totals differ from active mod counts.
- `exportpack` creates a new private `exports/pack-*/` with `client.zip` for Prism,
  `mods.tsv` and the explicit overlay order if present. Both commands also work offline as
  `java -jar server.jar modlist` and `java -jar server.jar exportpack`. They read disk, so
  finish edits and restart first. They are local operator commands only.

A generic export bundles the Loader, client mod archives, overlay order, basic compatibility
choices and a fresh friends profile. Live server configuration, accounts, roles, saves, TLS
keys and backups stay on the host. Put only reviewed client settings under
`client-files/config/` or in `client-files/mod-options.properties`. Review mods for server-only
code and check the rights to every file before sharing. The exporter cannot infer custom JVM
arguments, private assets or every side-specific requirement. Use a preset for complex packs.

## Dependencies

Run `java -jar server.jar exportpack --manifest-only` to omit the client ZIP. Manifest data
rows are the SHA-256 in lowercase, relative archive path and optional direct HTTPS URL separated
by tabs. No remote sources are supplied. To opt in, place one path and one authorized URL per
line, separated by a tab, in `mod-sources.tsv` on the host. Use public direct links without
credentials, signed parameters, redirects or custom ports. Do not publish links to private files.

Review the manifest and trust its author before fetching. From a separate folder with server.jar,
name the permitted domains explicitly, comma separated. Substitute the actual download host below.

```sh
java -jar server.jar fetchmods mods.tsv new-folder downloads.example.org --confirm
java -jar server.jar verifymods mods.tsv new-folder
```

Downloads go only to a new directory and are checked for ZIP format and SHA-256 before being
renamed. The limit is 256 MiB per download. Supply entries without URLs manually. A failed run
can leave verified files in the new folder. Verification covers listed archives only. It does
not validate the publisher, extra files, order or configuration. Keep any supplied
`jarmods.list` with the files. A manifest alone is not a playable instance.

## Prepared packs

Use the matching pair built with the [private preset command](release.md#private-presets).
Extract `server.zip` into a new `server/` folder. Keep `client.zip` beside that folder for
`exportpack`. This command checks the pinned client and archive list for a preset. Rebuild
after pack changes. Players import only `client.zip` into Prism. Start on loopback. For a
trusted Tailscale or Hamachi group, clear `server-ip`, restart and check the selected address.
Use unique test passwords. Keep plaintext Beta traffic off the public Internet.

When reporting a bug, include the preview, pack, steps, expected result and observed result.
Remove credentials, addresses and personal data. Do not attach the server folder or full logs.
