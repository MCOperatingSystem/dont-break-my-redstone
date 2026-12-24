package net.kinggregv.dbmr.mixin;

import net.kinggregv.dbmr.Alarms;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** A broken Restart Alarm drops a Restart Alarm, not a target. */
@Mixin(BlockBehaviour.class)
abstract class BlockBehaviourMixin {
	@Inject(method = "getDrops", at = @At("RETURN"), cancellable = true)
	private void dbmr$dropAlarm(BlockState state, LootParams.Builder params, CallbackInfoReturnable<List<ItemStack>> cir) {
		if (!state.is(Blocks.TARGET) || cir.getReturnValue().isEmpty()) return;
		Vec3 origin = params.getOptionalParameter(LootContextParams.ORIGIN);
		if (origin != null && Alarms.isAlarm(params.getLevel(), BlockPos.containing(origin))) {
			cir.setReturnValue(List.of(Alarms.item()));
		}
	}
}
