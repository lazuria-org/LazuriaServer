# Disposable account trial

Keep the host on 127.0.0.1. Beta sends commands in clear text in this local profile.
Choose a disposable test password, never a password from another account.

1. Unpack in a fresh directory. Run `java -jar server.jar` with Java 21.
2. Join `127.0.0.1:29391` with a stock Beta 1.7.3 client after the Done line.
3. Use `/register password password` with a unique 12–40 character value.
   Reconnect and use `/login password`. Test a claim and a home.
4. Type `stop` at the console. Restart and check your account and claim.

The server owns `auth/`. Keep it private and back it up together with the world and plugin data.
Never merge an empty store into a running installation. See LazuriaLoader's
`docs/reference/player-auth.md` for recovery, transport and host configuration.
