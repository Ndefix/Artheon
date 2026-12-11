package com.ndefix.artheon.mixin;

import com.ndefix.artheon.artifact.ArtifactHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class MixinServerPlayer {

    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void artheon$restoreArtifacts(ServerPlayer that, boolean keepEverything, CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        // Mirrors the conditions under which vanilla copies the inventory.
        boolean keep = keepEverything
                || self.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)
                || that.isSpectator();
        if (keep) {
            ArtifactHolder.containerOf(self).copyFrom(ArtifactHolder.containerOf(that));
        }
    }
}