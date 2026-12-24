package net.kinggregv.dbmr;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiPredicate;

/**
 * The Restart Alarm blocks. Players' games don't know new blocks, so an alarm is a vanilla target
 * block whose position is remembered here (dont-break-my-redstone.json in the world folder). A
 * target block already has a redstone power of its own, saved with the chunk, so an alarm that is
 * on stays on while the server is down.
 */
public final class Alarms {
	private static final String TAG = "dbmr_restart_alarm";
	/** How long an alarm waits before turning off, so it is still on when its chunk unloads. */
	private static final int OFF_DELAY = 40;
	private static final Gson GSON = new Gson();

	private static Path file;
	/** Dimension id -> positions (BlockPos.asLong). */
	private static Map<String, TreeSet<Long>> positions = new TreeMap<>();
	/** Alarms about to turn off, and the tick from which they've been waiting. */
	private static final Map<String, Map<Long, Integer>> offSince = new HashMap<>();

	private Alarms() {}

	/** Must stay the same as the result of data/dbmr/recipe/restart_alarm.json, or they won't stack. */
	public static ItemStack item() {
		ItemStack stack = new ItemStack(Items.TARGET);
		stack.set(DataComponents.ITEM_NAME, Component.literal("Restart Alarm"));
		stack.set(DataComponents.LORE, new ItemLore(List.of(
			Component.literal("Gives redstone power for the last minute before the server stops"))));
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		CompoundTag tag = new CompoundTag();
		tag.putBoolean(TAG, true);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		return stack;
	}

	public static boolean isAlarmItem(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return stack.is(Items.TARGET) && data != null && data.copyTag().contains(TAG);
	}

	public static boolean isAlarm(BlockGetter level, BlockPos pos) {
		if (!(level instanceof ServerLevel server)) return false;
		TreeSet<Long> set = positions.get(id(server));
		return set != null && set.contains(pos.asLong());
	}

	/** A target block was placed at {@code pos}: a Restart Alarm or a normal one. */
	public static void placed(ServerLevel level, BlockPos pos, ItemStack stack) {
		if (isAlarmItem(stack)) {
			if (positions.computeIfAbsent(id(level), k -> new TreeSet<>()).add(pos.asLong())) save();
		} else if (isAlarm(level, pos)) {
			positions.get(id(level)).remove(pos.asLong());
			save();
		}
	}

	/** Turns the alarms in running chunks on or off, and forgets the ones that are gone. */
	static void update(MinecraftServer server, BiPredicate<ServerLevel, BlockPos> on) {
		boolean changed = false;
		int now = server.getTickCount();
		for (ServerLevel level : server.getAllLevels()) {
			TreeSet<Long> set = positions.get(id(level));
			if (set == null) continue;
			Map<Long, Integer> waiting = offSince.computeIfAbsent(id(level), k -> new HashMap<>());
			for (long packed : List.copyOf(set)) {
				BlockPos pos = BlockPos.of(packed);
				if (!running(level, pos)) {
					waiting.remove(packed);
					continue;
				}
				BlockState state = level.getBlockState(pos);
				if (!state.is(Blocks.TARGET)) {
					set.remove(packed);
					waiting.remove(packed);
					changed = true;
				} else if (on.test(level, pos)) {
					waiting.remove(packed);
					setPower(level, pos, state, 15);
				} else if (state.getValue(BlockStateProperties.POWER) == 0) {
					waiting.remove(packed);
				} else if (now - waiting.computeIfAbsent(packed, k -> now) >= OFF_DELAY) {
					waiting.remove(packed);
					setPower(level, pos, state, 0);
				}
			}
		}
		if (changed) save();
	}

	/** Whether any alarm is in a chunk that is running now. */
	static boolean anyRunning(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			for (long packed : positions.getOrDefault(id(level), new TreeSet<>())) {
				if (running(level, BlockPos.of(packed))) return true;
			}
		}
		return false;
	}

	/** Whether redstone runs at {@code pos}: its chunk and the ones around it are loaded. */
	static boolean running(ServerLevel level, BlockPos pos) {
		int x = pos.getX() >> 4, z = pos.getZ() >> 4;
		return level.shouldTickBlocksAt(key(x, z)) && level.getChunkSource().getChunkNow(x, z) != null;
	}

	private static long key(int x, int z) {
		//? if >=26.1 {
		return net.minecraft.world.level.ChunkPos.pack(x, z);
		//?} else {
		/*return net.minecraft.world.level.ChunkPos.asLong(x, z);
		*///?}
	}

	private static void setPower(ServerLevel level, BlockPos pos, BlockState state, int power) {
		if (state.getValue(BlockStateProperties.POWER) != power) {
			level.setBlock(pos, state.setValue(BlockStateProperties.POWER, power), Block.UPDATE_ALL);
		}
	}

	private static String id(ServerLevel level) {
		return level.dimension().identifier().toString();
	}

	static void load(MinecraftServer server) {
		file = server.getWorldPath(LevelResource.ROOT).resolve("dont-break-my-redstone.json");
		positions = new TreeMap<>();
		offSince.clear();
		if (!Files.exists(file)) return;
		try {
			Map<String, TreeSet<Long>> read = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8),
				new TypeToken<TreeMap<String, TreeSet<Long>>>() {}.getType());
			if (read != null) positions = read;
		} catch (Exception e) {
			Dbmr.LOG.error("Couldn't read the Restart Alarms from {}", file, e);
			try {
				Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
			} catch (Exception ignored) {
				// it's only a spare copy
			}
		}
	}

	private static void save() {
		try {
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(tmp, GSON.toJson(positions), StandardCharsets.UTF_8);
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (Exception e) {
			Dbmr.LOG.error("Couldn't save the Restart Alarms to {}", file, e);
		}
	}
}
