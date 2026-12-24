package net.kinggregv.dbmr;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** config/dont-break-my-redstone.json, read when the server starts. */
public final class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("dont-break-my-redstone.json");

	/** How long before the server stops the alarms give power and players are told. 0 = stop at once. */
	public int secondsBeforeStop = 60;
	/** How long the chunks around a player stay loaded after they log off. 0 = off, -1 = until they come back. */
	public int secondsAfterLogoff = 60;
	/** Whether Restart Alarms near a player who logged off give power until those chunks unload. */
	public boolean alarmOnLogoff = true;

	private static Config instance;

	public static synchronized Config get() {
		if (instance == null) {
			instance = new Config();
			try {
				if (Files.exists(FILE)) {
					Config c = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), Config.class);
					if (c != null) instance = c;
				} else {
					Files.createDirectories(FILE.getParent());
					Files.writeString(FILE, GSON.toJson(instance), StandardCharsets.UTF_8);
				}
			} catch (Exception e) {
				Dbmr.LOG.warn("Couldn't read {}, using defaults", FILE, e);
			}
		}
		return instance;
	}
}
