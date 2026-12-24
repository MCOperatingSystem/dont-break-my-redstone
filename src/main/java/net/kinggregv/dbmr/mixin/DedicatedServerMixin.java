package net.kinggregv.dbmr.mixin;

import net.kinggregv.dbmr.Dbmr;
import net.minecraft.server.dedicated.DedicatedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An empty server doesn't pause while redstone still has to shut down. */
@Mixin(DedicatedServer.class)
abstract class DedicatedServerMixin {
	@Inject(method = "pauseWhenEmptySeconds", at = @At("HEAD"), cancellable = true)
	private void dbmr$dontPause(CallbackInfoReturnable<Integer> cir) {
		if (Dbmr.busy()) cir.setReturnValue(0);
	}
}
