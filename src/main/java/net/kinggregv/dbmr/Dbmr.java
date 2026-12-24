package net.kinggregv.dbmr;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Don't Break My Redstone: see Alarms, KeptChunks and StopCountdown. */
public final class Dbmr implements ModInitializer {
	public static final Logger LOG = LoggerFactory.getLogger("dont-break-my-redstone");
	private static final int TEST_SECONDS = 10;
	//? if >=26.4 {
	/*private static final net.minecraft.server.permissions.PermissionCheck OPERATORS = net.minecraft.commands.CommandPermissionLevels.LEVEL_GAMEMASTERS;
	*///?} else {
	private static final net.minecraft.server.permissions.PermissionCheck OPERATORS = Commands.LEVEL_GAMEMASTERS;
	//?}

	private static boolean closing;
	private static int testUntil;

	@Override
	public void onInitialize() {
		Config.get();
		ServerLifecycleEvents.SERVER_STARTING.register(Alarms::load);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> StopCountdown.started());
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			closing = true;
			StopCountdown.closing();
			KeptChunks.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(Dbmr::tick);
		ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> {
			KeptChunks.playerJoined(listener.player);
			Component stopping = StopCountdown.messageNow();
			if (stopping != null) listener.player.sendSystemMessage(stopping);
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, selection) -> dispatcher.register(
			Commands.literal("restartalarm").requires(Commands.hasPermission(OPERATORS))
				.then(Commands.literal("give").executes(c -> {
					var player = c.getSource().getPlayerOrException();
					var stack = Alarms.item();
					if (!player.getInventory().add(stack)) player.spawnAtLocation(player.level(), stack);
					return 1;
				}))
				.then(Commands.literal("test").executes(c -> {
					testUntil = c.getSource().getServer().getTickCount() + TEST_SECONDS * 20;
					c.getSource().sendSuccess(() -> Component.literal(
						"Every loaded Restart Alarm gives power for " + TEST_SECONDS + " seconds."), true);
					return 1;
				}))));
		if (System.getProperty("dbmr.smoketest") != null) SmokeTest.register();
	}

	private static void tick(MinecraftServer server) {
		if (closing) return;
		StopCountdown.tick(server);
		// during the countdown nothing is let go: whatever is loaded now stays loaded until the end
		boolean stopping = StopCountdown.running();
		if (!stopping) KeptChunks.update();
		if (server.getTickCount() % 5 != 0 || !server.isRunning()) return;
		boolean all = stopping || server.getTickCount() < testUntil;
		boolean logoff = Config.get().alarmOnLogoff;
		Alarms.update(server, (level, pos) -> all || logoff && KeptChunks.aboutToUnload(server, level, pos));
	}

	public static void playerLeft(ServerPlayer player) {
		if (!closing) KeptChunks.playerLeft(player);
	}

	/** Whether an empty server must keep running instead of pausing (pause-when-empty-seconds). */
	public static boolean busy() {
		return StopCountdown.running() || KeptChunks.any();
	}
}
