package net.kinggregv.dbmr;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * The wait before the server stops. Everything that stops a server ends up in
 * MinecraftServer.halt: /stop, a server app's Stop or Restart button and Ctrl+C (these close the
 * program, whose shutdown thread calls it), and the management protocol.
 */
public final class StopCountdown {
	/** Extra time the shutdown thread gives a stuck server before it goes ahead without it. */
	private static final int GRACE_SECONDS = 15;

	/** True from the first finished start until the server closes. */
	private static volatile boolean ready;
	/** System.nanoTime() at which the server stops, or null when it isn't stopping. */
	private static volatile Long end;
	private static volatile boolean over;
	private static int lastSaid;

	private StopCountdown() {}

	static void started() {
		end = null;
		over = false;
		ready = true;
	}

	static void closing() {
		ready = false;
		over = true;
	}

	public static boolean running() {
		return end != null && !over;
	}

	/**
	 * Called at the start of MinecraftServer.halt. Returns true if the server must not stop yet.
	 * With {@code wait} (the program is closing) the caller's thread waits here instead, because
	 * the program ends as soon as it returns.
	 */
	public static boolean holdBack(MinecraftServer server, boolean wait) {
		if (!ready || over) return false;
		if (server.isSameThread()) {
			if (running()) { // a second /stop
				over = true;
				return false;
			}
			return begin(server);
		}
		if (!wait) {
			server.execute(() -> server.halt(false));
			return true;
		}
		long deadline = System.nanoTime() + (Math.max(0, Config.get().secondsBeforeStop) + GRACE_SECONDS) * 1_000_000_000L;
		server.execute(() -> {
			if (!running() && !begin(server)) over = true;
		});
		while (!over && server.getRunningThread().isAlive() && System.nanoTime() - deadline < 0) {
			try {
				Thread.sleep(50);
			} catch (InterruptedException e) {
				break;
			}
		}
		over = true;
		return false;
	}

	/** Starts the countdown, unless there is nobody to tell and no alarm to turn on. */
	private static boolean begin(MinecraftServer server) {
		int seconds = Config.get().secondsBeforeStop;
		if (seconds <= 0 || server.getPlayerList().getPlayerCount() == 0 && !Alarms.anyRunning(server)) return false;
		end = System.nanoTime() + seconds * 1_000_000_000L;
		lastSaid = seconds + 1;
		Dbmr.LOG.info("Waiting {} seconds before stopping, so redstone can shut down. Use /stop again to stop now.", seconds);
		tick(server);
		return true;
	}

	static void tick(MinecraftServer server) {
		if (!running()) return;
		long left = end - System.nanoTime();
		if (left <= 0) {
			over = true;
			server.halt(false);
			return;
		}
		int seconds = (int) ((left + 999_999_999L) / 1_000_000_000L);
		if (seconds < lastSaid) {
			if (lastSaid > Config.get().secondsBeforeStop || seconds <= 5 || seconds == 10 || seconds == 30 || seconds % 60 == 0) {
				server.getPlayerList().broadcastSystemMessage(message(seconds), false);
			}
			lastSaid = seconds;
		}
	}

	/** What a player who joins during the countdown is told, or null. */
	static Component messageNow() {
		Long e = end;
		return e == null || over ? null : message((int) ((e - System.nanoTime() + 999_999_999L) / 1_000_000_000L));
	}

	private static Component message(int seconds) {
		String time = seconds >= 60 && seconds % 60 == 0
			? seconds / 60 + (seconds == 60 ? " minute" : " minutes")
			: seconds + (seconds == 1 ? " second" : " seconds");
		return Component.literal("The server stops in " + time + ".").withStyle(ChatFormatting.GOLD);
	}
}
