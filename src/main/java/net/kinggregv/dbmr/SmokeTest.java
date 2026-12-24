package net.kinggregv.dbmr;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;

/**
 * Automated check on a real server, run by smoketest.sh in two parts: "first" places alarms, logs
 * a player off and on, breaks an alarm and uses /stop; "second" starts the same world again and
 * waits for smoketest.sh to close the program (SIGINT, what a server app's Stop button does).
 * Each writes OK or FAILED and the reason to smoketest-first.txt (or second) in the server's folder.
 */
final class SmokeTest {
	private static final BlockPos ALARM = new BlockPos(5000, 100, 5000);
	private static final BlockPos LAMP = ALARM.above();
	private static final BlockPos PLAIN = ALARM.offset(4, 0, 0);
	private static final int SECONDS = 6;

	private static final String part = System.getProperty("dbmr.smoketest");
	private static int step;
	private static int stepTick;
	private static long mark;
	private static ServerPlayer player;
	private static UUID id = UUID.randomUUID();

	private SmokeTest() {}

	static void register() {
		Config.get().secondsBeforeStop = SECONDS;
		Config.get().secondsAfterLogoff = SECONDS;
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			try {
				check(step == 100 || step == 3 && part.equals("second") || server.getTickCount() - stepTick < 600, "stuck");
				if (part.equals("second")) second(server);
				else first(server);
			} catch (Throwable t) {
				fail(t);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			try {
				double waited = (System.nanoTime() - mark) / 1e9;
				check(step == 100, "stopped at step " + step);
				check(waited >= SECONDS - 0.2 && waited < SECONDS + 3, "waited " + waited + " s before stopping");
				check(power(server) == 15 && lit(server), "alarm not on when the server stopped");
				report("OK");
			} catch (Throwable t) {
				fail(t);
			}
		});
	}

	private static void first(MinecraftServer server) throws Exception {
		ServerLevel level = server.overworld();
		int waited = server.getTickCount() - stepTick;
		switch (step) {
			case 0 -> {
				join(server);
				next(server);
			}
			case 1 -> {
				if (!Alarms.running(level, ALARM)) return;
				var ops = RegistryOps.create(JsonOps.INSTANCE, server.registryAccess());
				var recipe = JsonParser.parseReader(new InputStreamReader(
					SmokeTest.class.getResourceAsStream("/data/dbmr/recipe/restart_alarm.json"))).getAsJsonObject();
				ItemStack crafted = ItemStack.CODEC.parse(ops, recipe.get("result")).getOrThrow();
				check(ItemStack.isSameItemSameComponents(crafted, Alarms.item()), "crafted alarm isn't the dropped alarm: " + crafted);
				check(server.getRecipeManager().getRecipes().stream().anyMatch(r -> r.id().toString().contains("dbmr:restart_alarm")), "recipe not loaded");

				place(level, ALARM, Alarms.item());
				place(level, PLAIN, new ItemStack(Items.TARGET));
				level.setBlock(LAMP, Blocks.REDSTONE_LAMP.defaultBlockState(), Block.UPDATE_ALL);
				check(Alarms.isAlarm(level, ALARM) && !Alarms.isAlarm(level, PLAIN), "only the alarm is an alarm");
				check(!pushable(level, ALARM) && pushable(level, PLAIN), "pistons");
				hit(level, ALARM);
				hit(level, PLAIN);
				check(power(server) == 0, "an arrow set the alarm off");
				check(level.getBlockState(PLAIN).getValue(BlockStateProperties.POWER) > 0, "a normal target works no more");
				check(Alarms.isAlarmItem(drop(level, ALARM)) && !Alarms.isAlarmItem(drop(level, PLAIN)), "drops");
				level.destroyBlock(PLAIN, false);
				leave();
				next(server);
			}
			case 2 -> {
				if (waited < 20) return;
				check(server.getPlayerList().getPlayerCount() == 0, "player still there");
				check(Alarms.running(level, ALARM), "chunks unloaded at once after a log-off");
				check(power(server) == 15 && lit(server), "alarm off after a log-off");
				next(server);
			}
			case 3 -> {
				if (System.nanoTime() - mark < (SECONDS - 1) * 1_000_000_000L) {
					check(Alarms.running(level, ALARM), "chunks unloaded too early");
					return;
				}
				if (Alarms.running(level, ALARM)) {
					check(waited < 400, "chunks never unloaded");
					return;
				}
				// the pause of an empty server is off while chunks are kept, and back afterwards
				check(!Dbmr.busy(), "still busy");
				join(server);
				next(server);
			}
			case 4 -> {
				if (!Alarms.running(level, ALARM)) return;
				check(power(server) == 15, "alarm turned off before its chunk unloaded");
				next(server);
			}
			case 5 -> {
				if (waited < 60) return;
				check(power(server) == 0 && !lit(server), "alarm still on after the player came back");
				// broken, it is forgotten; placed again, it works again
				level.destroyBlock(ALARM, true);
				next(server);
			}
			case 6 -> {
				if (waited < 10) return;
				check(!Alarms.isAlarm(level, ALARM), "broken alarm not forgotten");
				place(level, ALARM, Alarms.item());
				run(server, "restartalarm test");
				next(server);
			}
			case 7 -> {
				if (waited == 10) check(power(server) == 15, "/restartalarm test");
				if (waited < 260) return;
				check(power(server) == 0, "/restartalarm test didn't end");
				mark = System.nanoTime();
				step = 100;
				run(server, "stop");
				check(server.isRunning() && StopCountdown.running(), "/stop didn't wait");
			}
			default -> { }
		}
	}

	private static void second(MinecraftServer server) {
		switch (step) {
			case 0 -> {
				id = new UUID(0, 1);
				join(server);
				next(server);
			}
			case 1 -> {
				if (!Alarms.running(server.overworld(), ALARM)) return;
				check(power(server) == 15, "alarm wasn't saved as on");
				next(server);
			}
			case 2 -> {
				if (server.getTickCount() - stepTick < 60) return;
				check(power(server) == 0 && !lit(server), "alarm still on after the restart");
				step = 3;
				report("READY");
			}
			case 3 -> {
				if (!StopCountdown.running()) return;
				mark = System.nanoTime();
				step = 100;
			}
			default -> { }
		}
	}

	private static void join(MinecraftServer server) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(id, "tester"), false);
		player = new ServerPlayer(server, server.overworld(), cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.CREATIVE);
		player.teleportTo(server.overworld(), ALARM.getX() + 0.5, ALARM.getY() + 2, ALARM.getZ() + 2.5, Set.of(), 0, 0, true);
		player.getAbilities().flying = true;
		// what a real player's next movement packet does: load the chunks at the new place
		server.overworld().getChunkSource().move(player);
	}

	private static void leave() {
		mark = System.nanoTime();
		player.connection.onDisconnect(new DisconnectionDetails(Component.literal("test")));
	}

	/** Places a block the way a player does, against a stone block below. */
	private static void place(ServerLevel level, BlockPos pos, ItemStack stack) {
		level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos.below(), false));
		check(level.getBlockState(pos).is(Blocks.TARGET), "block not placed");
	}

	private static void hit(ServerLevel level, BlockPos pos) {
		//? if >=26.2 {
		var arrow = net.minecraft.world.entity.EntityTypes.ARROW.create(level, EntitySpawnReason.COMMAND);
		//?} else {
		/*var arrow = net.minecraft.world.entity.EntityType.ARROW.create(level, EntitySpawnReason.COMMAND);
		*///?}
		var state = level.getBlockState(pos);
		state.onProjectileHit(level, state, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false), arrow);
	}

	private static boolean pushable(ServerLevel level, BlockPos pos) {
		return PistonBaseBlock.isPushable(level.getBlockState(pos), level, pos, Direction.NORTH, true, Direction.NORTH);
	}

	private static ItemStack drop(ServerLevel level, BlockPos pos) {
		return Block.getDrops(level.getBlockState(pos), level, pos, null, null, ItemStack.EMPTY).getFirst();
	}

	private static int power(MinecraftServer server) {
		return server.overworld().getBlockState(ALARM).getValue(BlockStateProperties.POWER);
	}

	private static boolean lit(MinecraftServer server) {
		return server.overworld().getBlockState(LAMP).getValue(BlockStateProperties.LIT);
	}

	private static void run(MinecraftServer server, String command) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
	}

	private static void next(MinecraftServer server) {
		step++;
		stepTick = server.getTickCount();
	}

	private static void check(boolean ok, String problem) {
		if (!ok) throw new IllegalStateException("step " + step + ": " + problem);
	}

	/** Into a file: Loom's logging already closes when the program is asked to stop. */
	private static void report(String result) {
		try {
			Files.writeString(Path.of("smoketest-" + part + ".txt"), result);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void fail(Throwable t) {
		t.printStackTrace();
		report("FAILED " + t);
		Runtime.getRuntime().halt(1);
	}
}
