package net.kinggregv.dbmr.mixin;

import net.kinggregv.dbmr.Dbmr;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A player is leaving and their chunks are still loaded. (Fabric's own disconnect event can come
 * from a network thread, where chunks can't be touched.)
 */
@Mixin(PlayerList.class)
abstract class PlayerListMixin {
	@Inject(method = "remove", at = @At("HEAD"))
	private void dbmr$left(ServerPlayer player, CallbackInfo ci) {
		Dbmr.playerLeft(player);
	}
}
