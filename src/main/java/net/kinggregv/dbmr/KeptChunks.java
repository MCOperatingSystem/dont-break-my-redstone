package net.kinggregv.dbmr;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The chunks that keep running after the player who was loading them logged off. */
final class KeptChunks {
	/** Not registered: only tickets that are saved with the world need to be, and these aren't. */
	private static final TicketType TICKET = new TicketType(TicketType.NO_TIMEOUT,
		TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE);

	/** {@code until} is a System.nanoTime(), or null to keep them until the player comes back. */
	private record Area(ServerLevel level, ChunkPos center, int distance, Long until) {
		/** From this distance the ticket makes the same chunks run as the player did. */
		int radius() {
			return distance + 2;
		}

		boolean sameTicket(Area o) {
			return level == o.level && center.equals(o.center) && distance == o.distance;
		}
	}

	private static final Map<UUID, Area> areas = new HashMap<>();

	private KeptChunks() {}

	static void playerLeft(ServerPlayer player) {
		int seconds = Config.get().secondsAfterLogoff;
		if (seconds == 0) return;
		playerJoined(player);
		ServerLevel level = player.level();
		Area area = new Area(level, player.chunkPosition(), level.getServer().getPlayerList().getSimulationDistance(),
			seconds < 0 ? null : System.nanoTime() + seconds * 1_000_000_000L);
		areas.put(player.getUUID(), area);
		level.getChunkSource().addTicketWithRadius(TICKET, area.center, area.radius());
	}

	static void playerJoined(ServerPlayer player) {
		remove(player.getUUID());
	}

	private static void remove(UUID id) {
		Area area = areas.remove(id);
		// two players who left from the same chunk share one ticket
		if (area != null && areas.values().stream().noneMatch(area::sameTicket)) {
			area.level.getChunkSource().removeTicketWithRadius(TICKET, area.center, area.radius());
		}
	}

	/** Lets go of the chunks whose time is up. */
	static void update() {
		long now = System.nanoTime();
		for (Map.Entry<UUID, Area> e : Map.copyOf(areas).entrySet()) {
			if (e.getValue().until != null && now - e.getValue().until >= 0) remove(e.getKey());
		}
	}

	static boolean any() {
		return !areas.isEmpty();
	}

	/** The server is closing: it drops every ticket itself. */
	static void clear() {
		areas.clear();
	}

	/** Whether the chunk at {@code pos} is about to unload because the last player there logged off. */
	static boolean aboutToUnload(MinecraftServer server, ServerLevel level, BlockPos pos) {
		int x = pos.getX() >> 4, z = pos.getZ() >> 4;
		boolean kept = false;
		for (Area a : areas.values()) {
			if (a.level != level || !near(a.center, x, z, a.distance + 1)) continue;
			if (a.until == null) return false;
			kept = true;
		}
		if (!kept) return false;
		int distance = server.getPlayerList().getSimulationDistance() + 1;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p.level() == level && near(p.chunkPosition(), x, z, distance)) return false;
		}
		return true;
	}

	private static boolean near(ChunkPos c, int x, int z, int distance) {
		//? if >=26.1 {
		int cx = c.x(), cz = c.z();
		//?} else {
		/*int cx = c.x, cz = c.z;
		*///?}
		return Math.max(Math.abs(cx - x), Math.abs(cz - z)) <= distance;
	}
}
