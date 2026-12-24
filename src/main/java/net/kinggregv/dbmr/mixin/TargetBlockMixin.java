package net.kinggregv.dbmr.mixin;

import net.kinggregv.dbmr.Alarms;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.TargetBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Shooting a Restart Alarm doesn't set it off. */
@Mixin(TargetBlock.class)
abstract class TargetBlockMixin {
	@Inject(method = "updateRedstoneOutput", at = @At("HEAD"), cancellable = true)
	private static void dbmr$ignoreHits(LevelAccessor level, BlockState state, BlockHitResult hit, Entity entity,
			CallbackInfoReturnable<Integer> cir) {
		if (Alarms.isAlarm(level, hit.getBlockPos())) cir.setReturnValue(0);
	}
}
