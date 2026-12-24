For **Minecraft 1.21.11, 26.1, 26.1.1, 26.1.2, 26.2, 26.3 and 26.4** (Fabric servers). Each jar is named after the Minecraft version it's for: `dont-break-my-redstone-VERSION+MINECRAFT-fabric.jar`. Only the server needs it.

- **Restart Alarm:** a block that gives redstone power for the last minute before the server stops. Craft it from a target and a clock.
- **Stopping waits a minute:** `/stop` and a server app's Stop and Restart buttons count down in chat first. `/stop` twice stops at once.
- **Logging off:** the chunks a player was running keep running for a minute, with the alarms there on, so redstone can shut down before they unload.

**Requires:** Fabric Loader 0.20.1+, Fabric API, Java 21 (1.21.11) or 25 (26.x).
