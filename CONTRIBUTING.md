# Contributing

Read [the project boundaries](docs/architecture.md). Keep the public plugin API as the only
Loader dependency of plugin code. Use Java 8 language and library features for plugins,
JDK 21 for build tools, and English for documentation and command messages.

1. Change a plugin under `src/plugins/<name>/java/` and add an isolated case under
   `src/test/java/`. Use `NativeFixture` for time, player position and item delivery.
2. Run `./server check` or `.\server.cmd check`. Tests write only to temporary folders.
3. For a packaging change update `src/playtest/java/`, run `dist` then `playtest`.
   Update the operator guide in the same change. See [release checks](docs/release.md).
4. Report the exact commands, pack and guest type used, and whether an existing save was opened.
   Keep game files, mod archives, credentials, saves and logs outside Git.

## Update the Loader pin

[loader.properties](prebuilt/loader.properties) records the exact Loader commit, version and
SHA-256 hashes. To check the source of a release, build that commit in a clean Loader checkout
with `./lazuria check`. Then run the following in LazuriaServer. On Windows use `.\server.cmd`.

```sh
./server verify-loader /path/to/LazuriaLoader
```

This optional command checks the checkout revision, working tree and three rebuilt JARs.
It writes no files and never fetches a remote. Ordinary development requires only this repository.
The installer carries its upstream notices.

Build a reviewed Loader revision with `./lazuria check`. From its `target/loader/dist/`,
copy the versioned plugin API, native test kit and installer to `prebuilt/` as one update.
Verify their SHA-256 hashes independently, record the full commit ID, replace the pins in
`loader.properties` and update the API path in `playtest.toml` for a version change.
Drop superseded files. Run both projects' checks and the affected live probes. Test a fresh
clone of this repository without a Loader, Boron or private pack checkout.
