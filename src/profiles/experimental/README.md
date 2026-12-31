# Lazuria Experimental 0.1 RC3

A fresh Beta 1.7.3 world for a small group of friends. Everyone uses the same client.
Expect changes and possible world resets. Read [known issues](KNOWN-ISSUES.md) before playing.

## Players

1. Import **client.zip** as an instance in Prism Launcher or MultiMC. Select 64-bit Java 21.
   The first launch needs internet access for game files and libraries. Use your own game account.
2. Open Multiplayer and use the address from your host. Wait for the server to print `Done`.
3. Use `/register password password` once, then `/login password` when returning.
   Choose 12–40 characters without spaces. Use a unique password for each server.
   Beta displays your typing and client mods can read it. Avoid streaming this step.

Use `/claim` for the chunk under your feet, `/claiminfo` to check ownership and `/unclaim` to release it.
Try `/sethome`, `/home`, `/tpa Alex`, `/tpaccept`, `/kit starter`, `/role` and `/esshelp`.

## Host a new world

Extract **server.zip** into a new private directory. Keep the files together.
Connect to the trusted Tailscale or Hamachi network you want to share with first.
The default server starts on that VPN when it recognizes a single address.
For a private first registration, set `server-ip=127.0.0.1` before launching.
Open a terminal in the server directory and run the following command with 64-bit Java 21.

```sh
java -jar server.jar
```

First startup downloads missing libraries and game dependencies. Wait for `Done` and use
the address shown after `Join`, including on the host PC. Type `stop` in the server console and
wait for the verified backup message before closing the terminal. Share only the original client
ZIP and the join address. Keep your server folder, backups and account files private.

## Upgrade an existing RC2 host

Stop the server and make a private backup of the entire directory first. Keep the old server.jar
and `mods/lazuria-loader-b1.7.3-client-0.1.0.jar` outside the server folder for rollback. Copy only
the new server.jar from server.zip into the existing folder. It installs its matching loader
on startup. Preserve your existing accounts, plugins, mods and saves. To opt into automatic
local or VPN selection, remove the old `lazuria-network=local` or `lazuria-network=vpn` line
and leave `server-ip=` empty. Keep `lazuria-network=tls` for public servers.

## Invite friends

Leave `server-ip=` empty for automatic selection. No network mode line is needed.
The server checks active adapters at each startup and listens on one address.
With several VPN addresses it stays local and lists the choices. To select one,
stop the server, set `server-ip` to its exact IPv4 and restart.

| Host setup | Setting in server.properties | Example join address |
| --- | --- | --- |
| Only Tailscale active | Leave defaults | 100.80.12.34 |
| Only Hamachi active | Leave defaults | 25.30.40.50 |
| No recognized VPN, or several | Leave defaults for local play | 127.0.0.1 |
| Choose one active VPN | server-ip=100.80.12.34 | 100.80.12.34 |
| Force local play | server-ip=127.0.0.1 | 127.0.0.1 |
| Internet with TLS | lazuria-network=tls and the local server-ip behind the router | play.example.org |

Keep `online-mode=false`, `player_auth` and `network_from_properties` as shipped.
Existing explicit `local`, `vpn` and `tls` choices are respected.

Replace the examples with your own addresses. The default TCP game port is 25565.
If you change `server-port`, append it, for example `100.80.12.34:25570`.
The client requires TLS for ordinary remote addresses. It never retries a failed TLS handshake
in plaintext. In local mode use exactly `127.0.0.1`.

**VPN** Use the IP shown by the running [Tailscale](https://tailscale.com/kb/1015/100.x-addresses)
or [Hamachi](https://support.logmein.com/central/help/why-do-i-get-request-timed-out-when-trying-to-ping-a-computer-en1)
app. Verify that every player is connected to the same trusted, encrypted VPN and that
traffic to the host goes through it. Restrict firewall access to that adapter and your friends.
Enter just the VPN IPv4, with the port if it changed. The friends profile checks the local
address and active adapter used by each connection before sending game or account data.
On a recognized Tailscale or Hamachi adapter with matching addresses, the VPN protects the
traffic instead of game TLS. An IP range alone cannot establish this. A generic or renamed
adapter may be unrecognized. In that case ordinary addresses still require TLS.
The old explicit `vpn+` form remains available only for a trusted tunnel you have verified.
Never forward a VPN or local game listener to the internet. No public certificate is needed in VPN mode.

**Internet** Set `lazuria-network=tls`. Forward the game TCP port to the server. For
[HTTP-01](https://letsencrypt.org/docs/challenge-types/), forward public TCP 80 to the local
validation port (default 8080) and maintain this route for renewal. Start in a terminal.
Only approve the server-side lego download and type `ACCEPT` if you agree to issuance,
renewals and the [subscriber agreement](https://letsencrypt.org/repository/).
Use a public DNS name or IPv4 you control. Wait for the TLS status and `Done`.
Players use that exact certified address with no prefix. No extra certificate files are
installed on their computers. Verify access from another network before inviting anyone.
Keep a TLS installation separate from local and VPN profiles.

## Operate the server

- Start with `max-players=10` and `view-distance=4`. These are starting settings, not a capacity guarantee.
  Use a separate folder for each world. Never change only `level-name` and reuse another world's claims.
- Registration is open for new names. Reserve names in `auth/reserved.txt` before inviting players.
  Register your own name locally first. Verify the player independently before using
  `auth approve Alex 12345678` with their actual waiting-room code. Never ask for a password.
  Use `auth status Alex` to check a name, `auth lock Alex` to lock it and `auth unlock Alex` to unlock.
  For recovery, verify the person again before `auth reset Alex 12345678`. Accounts are server-local.
- The console accepts `perm set Alex moderator` or `perm set Alex admin`. Operator status is separate.
  To limit admission further, use `white-list=true` and `white-list.txt`, one name per line.
  See CLAIMS.md, ESSENTIALS.md and PERMISSIONS.md inside server.zip for commands and permissions.
- Every 200 ticks, `server.log` records TPS, guests, chunks, heap and tick CPU time.
  Check `console.log` for mod warnings or a crash. Keep logs private. If the server crashes,
  copy its directory before restarting and record the time, dimension, steps and mod names.
- `lazuria-backups=3` keeps the latest three private snapshots after clean stops or restarts.
  The launcher verifies the ZIP before rotating old snapshots. Set 0 to disable, up to 30 to retain more.
  There is no new snapshot on a crash. Use `stop` often enough for the session and keep an off-device copy.
  Each snapshot includes the game save, player data, account verifiers, claims, roles, plugins, mods
  and server settings. TLS keys, ACME state and external secrets require a separate private backup.
- To restore, keep the old folder untouched, extract a trusted backup into a **new empty folder**,
  restore TLS material separately if used, and review the binding before starting the restored server.
  Check `auth status`, `role`, inventory and `/claiminfo` before reopening. Never combine a rolled-back
  world with newer accounts, claims or kit deadlines.
