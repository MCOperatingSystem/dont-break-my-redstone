package net.kinggregv.dbmr.mixin;

import net.kinggregv.dbmr.Alarms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pistons can't move a Restart Alarm: it is remembered by its position. */
@Mixin(PistonBaseBlock.class)
abstract class PistonBaseBlockMixin {
	@Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
	private static void dbmr$dontMove(BlockState state, Level level, BlockPos pos, Direction direction,
			boolean allowDestroy, Direction connection, CallbackInfoReturnable<Boolean> cir) {
		if (state.is(Blocks.TARGET) && Alarms.isAlarm(level, pos)) cir.setReturnValue(false);
	}
}
