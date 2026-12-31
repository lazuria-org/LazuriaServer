# Working on LazuriaServer

Read [the contributor guide](CONTRIBUTING.md). Keep plugin code in `src/plugins/`,
behavior tests in `src/test/` and packaged-file tests in `src/playtest/`. Refer to
[architecture](docs/architecture.md) for Loader and pack changes.

Use `./server check` for native changes and `./server dist` then `./server playtest` for packaging.
Keep the offline build independent of private inputs and sibling repositories. Keep trusted
upstream artifacts together with their pins. Never commit game files, private mod archives,
accounts, worlds or logs.
