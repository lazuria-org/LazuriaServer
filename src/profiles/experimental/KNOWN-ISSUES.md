# Experimental 0.1 RC3 limits

- This build requires the matching SilverPack client. Stock Beta clients and arbitrary Bukkit,
  CraftBukkit or modern Fabric plugins are outside this trial. Use only trusted code.
- The first visit to a dimension can pause the game. Essentials travel is limited to the current
  dimension. Use normal portals between dimensions and wait for the destination to load.
- Empty machines before removal. The host rejects a guest's final mining step on known nonempty
  blueprint libraries, assembly tables, Railcraft sheep and tank detectors and three Advanced Machines.
  This check does not protect every mod, wrench, explosion, automation path or single-player world.
- Claims cover 16 by 16 columns within a dimension. Each player starts with up to 16 claims.
  Strict protection can also block the owner's automation, fluid updates, redstone and growth.
  Claim sharing is disabled. PvP remains enabled. Claims do not block travel.
  Mods that cache inventory references or mutate their own data directly can bypass world hooks.
  There is no general guarantee against duplication, data loss or interrupted saves.
- A mod warning during startup can refer to old online version checks or missing optional resources.
  Read console.log if the server does not reach Done or a mod behaves unexpectedly.
- The server selects one address at startup. Restart after changing VPNs. With two active VPN
  addresses it stays on this computer until you set `server-ip` to the one you want.
- Automatic VPN recognition uses numeric IPv4 addresses and the active adapter's name or description.
  DNS names and unidentified adapters still use TLS. Userspace VPNs without a matching adapter
  are outside automatic detection. The loader cannot verify that a VPN encrypts the connection.
- VPN mode relies on the VPN for transport protection. Neither an address range nor a whitelist
  authenticates the person using a name. Never use a password from another service.
- No sustained 50-player gameplay or 24-hour stability result is claimed. Start with a disposable world.
