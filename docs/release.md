# Release checklist

Run `./server dist` and `./server playtest` before assembling a private trial. Verify the seven
local files against `target/server/dist/SHA256SUMS.txt`. Never place private release output
inside the tracked tree. Use a clean pack source and an empty destination outside this checkout.

## Public preview

Publish only `target/server/dist/server.jar` and its checksum. The installed profile is built
from the pinned launcher and the three plugin JARs with the defaults under `src/profiles/standalone/`.
Start in a new folder, connect on loopback, then stop, restart and check the same account.
Test a missing store in a disposable copy. Never publish a running directory.

## Private presets

Run `./server presets /path/to/LazuriaPacks /path/to/new-private-folder` with Java 21 and
trusted, clean sources. This optional build reads the three pack definitions and cached sound
effects under `local/mojang/` offline. No other build needs these inputs. Keep the output outside
both repositories. It contains MangoPack, SilverPack and the combined preset, each with the
same public server.jar inside server.zip, native plugins, a separate client.zip, a SHA-256
manifest of client archives and checksums. Boron is not added separately. Layers follow
the private definitions. The combined pack keeps its explicit mod preferences.

Check the archives in disposable directories as described in the [pack guide](packs.md).
Verify server shutdown and restart, client registration and login, resolver output, the
overlay order and server-only files. Do not attach these files to a public release.

## Friends trial

Run from LazuriaServer with JDK 21. On Windows replace `./server` with `.\server.cmd`.

```sh
./server friends /path/to/LazuriaPacks/packs/silverpack/game /path/to/boron.jar /path/to/new-release
```

The [RC3 profile](../src/profiles/experimental/README.md) expects the 26 SilverPack
archives and options used by the trial, plus Boron with SHA-256
`1491fc9a3a18f53c16dbc87e68662abb7e79b9d2b3ed2094b5bfee5559241817`.
The assembler reads only `mod-options.properties` and the JAR and ZIP files in `mods/`.
It adds the supplied archive as `mods/boron.jar` and verifies the [combined digest](../src/profiles/experimental/pack.sha256)
before packaging either side. The digest covers the UTF-8 list of normalized relative paths
in lexical order, one line of lowercase SHA-256, two spaces, path and LF per input.
Use a new profile revision for a different mod set. Never repin an existing trial silently.

The new directory contains `server.zip`, `client.zip`, two guides and `SHA256SUMS.txt`.
Keep the private archives out of Git. The existing LazuriaPacks commands still use their own
Loader pin. They do not rebuild this profile.

1. Verify each checksum. Inspect both ZIPs for identical mod bytes and the matching Loader.
   The server account store starts with the header alone.
2. Use a disposable world on an isolated network. Start with `java -jar server.jar` and
   import the unmodified client. Register, disconnect and log in again. Check claims and a kit.
3. Check the Loader's `src/playtest/probes/plugins/README.md` when a world hook or mod changes.
   Use the real quarry, cross-border inventory and guest scenarios in disposable copies.
4. Stop, verify the backup and try restoring into a new directory before an upgrade.
   Review [known limits](../src/profiles/experimental/KNOWN-ISSUES.md). A successful join
   does not measure sustained load or validate every machine.
