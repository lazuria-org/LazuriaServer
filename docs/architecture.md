# Project boundaries

| Repository | Owns | Validates |
| --- | --- | --- |
| LazuriaLoader | Game adapter, mod patches, network and login, server bootstrap, synchronous plugin API and optional Bukkit bridge | Host rules, world hooks, thread ownership, protocol and mod probes |
| LazuriaServer | Native plugins, operator defaults, profiles, distribution and its instructions | Plugin behavior, discovery from packaged JARs, profile contents and assembled host |
| LazuriaPacks | Private mod archives and pack options | Pack inventory, original archives and existing pack workflow |
| Boron | Performance work and adapters | Control runs and performance regressions |
| LazuriaDocs | Site and curated project documentation | Site build and selected source revisions |

A quarry illustrates the boundary. The Loader intercepts the supported write before drops and
supplies the actor, target and cause. Claims decides whether the actor can change the chunk.
The private pack supplies the real quarry for a regression run. A new write path belongs in
the Loader. A different owner rule belongs here. A hook cannot cover every direct field write.

## What has a source tree

LazuriaLoader, LazuriaServer and Boron use `src/` for Java code and fixtures. Commands live
at the root, and generated distribution files stay out of Git. In this project, `src/plugins/`
contains one module per plugin, `src/main/` supplies the launcher's first-run profile, `src/profiles/` contains the templates and `src/tools/` builds releases.
The source-mode launcher is in `build/Build.java`, as in LazuriaLoader.

- `src/test/java` runs offline via `check`. The native host runs against a simulated world.
  A separate JVM discovers the built JARs from disk with the default roles.
- `src/playtest/java` exercises the packaged files via `playtest.toml`. It needs no live game.
- Loader's `src/playtest/probes/plugins/` holds the live probes that require game mappings,
  local game inputs or the actual mod. See [the release checklist](release.md).

LazuriaPacks centers on `packs/` and its root launcher. LazuriaDocs centers on `app/`,
`components/` and `content/`. A single build script or a collection of content does not
need a Java source tree. Each project exposes its own entry point and documents its inputs.

## Dependency direction

LazuriaLoader builds the three versioned [pinned inputs](../prebuilt/loader.properties).
A plugin compiles against the API alone. The native test kit contains the Loader's real
plugin runtime without game classes. Only native plugin paths are covered. The optional
Bukkit bridge runs in the full host. The installer creates a matching host and client.
All three files come from one build. No Server command searches for another checkout,
updates a Git submodule, or silently downloads a different build.

Maintainers can [compare an explicit Loader checkout](../CONTRIBUTING.md#update-the-loader-pin)
with the pinned revision and all three binary inputs using `verify-loader`.

The private friends assembly reads a clean game directory plus a separate Boron JAR.
No private assets, worlds or accounts enter the source repository. The pre-existing
LazuriaPacks loader pin is independent. The Server build never follows that submodule.
