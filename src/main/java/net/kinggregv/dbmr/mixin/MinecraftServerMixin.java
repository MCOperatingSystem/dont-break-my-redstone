package net.kinggregv.dbmr.mixin;

import net.kinggregv.dbmr.StopCountdown;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The server stops only after the countdown. */
@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
	@Inject(method = "halt", at = @At("HEAD"), cancellable = true)
	private void dbmr$countDownFirst(boolean wait, CallbackInfo ci) {
		if (StopCountdown.holdBack((MinecraftServer) (Object) this, wait)) ci.cancel();
	}
}
