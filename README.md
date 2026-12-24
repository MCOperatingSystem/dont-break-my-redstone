# Don't Break My Redstone

A server-side Fabric mod that lets redstone shut down cleanly before the server stops or its chunks
unload. Players join with a normal, unmodded game.

Minecraft 1.21.11, 26.1, 26.1.1, 26.1.2, 26.2, 26.3 and 26.4. Requires Fabric API.

## Restart Alarm

A block that gives redstone power (strength 15, on every side) for the last minute before the
server stops. Craft it from a **target** and a **clock**, or use `/restartalarm give`.

- It looks like a target block, because players' games don't know new blocks. Shooting it does
  nothing, pistons can't move it, and it drops itself.
- It stays on while the server is down and turns off 2 seconds after its chunk runs again.
- `/restartalarm test` turns every loaded alarm on for 10 seconds.

## Stopping waits a minute

`/stop`, Ctrl+C and the Stop and Restart buttons of server apps that send either one (such as
MC OS Server) wait 60 seconds first. Players see a countdown in chat.

- `/stop` a second time stops at once.
- With nobody online and no loaded alarm, the server stops at once.
- A server app that force-closes a server after a while has to allow more than a minute.

## Logging off

The chunks a player was running keep running for 60 seconds after they log off. If nobody else is
near, the alarms there turn on for that minute, so redstone can shut down before the chunks unload.

## Settings

`config/dont-break-my-redstone.json`, read when the server starts:

| Setting | Default | |
| --- | --- | --- |
| `secondsBeforeStop` | 60 | Length of the countdown. 0 = stop at once |
| `secondsAfterLogoff` | 60 | How long chunks stay after a log-off. 0 = off, -1 = until the player is back or the server stops |
| `alarmOnLogoff` | true | Alarms also turn on for a log-off |

## Building

`./gradlew build` builds a jar for every Minecraft version into `versions/<mc>/build/libs`
(JDK 25). `./smoketest.sh 26.3 1.21.11` checks the mod on real servers. Every merge to `main`
publishes a release with all jars and `builds.json`.

## License

GPL-3.0-or-later
