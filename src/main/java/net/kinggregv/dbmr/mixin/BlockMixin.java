package net.kinggregv.dbmr.mixin;

import net.kinggregv.dbmr.Alarms;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remembers where a Restart Alarm is placed. */
@Mixin(Block.class)
abstract class BlockMixin {
	@Inject(method = "setPlacedBy", at = @At("HEAD"))
	private void dbmr$placed(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack, CallbackInfo ci) {
		if (state.is(Blocks.TARGET) && level instanceof ServerLevel server) Alarms.placed(server, pos, stack);
	}
}
