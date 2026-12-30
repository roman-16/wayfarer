package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.desert.Desert;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "causeFoodExhaustion", at = @At("HEAD"), cancellable = true)
    private void wayfarer$runWithoutHunger(float exhaustion, CallbackInfo info) {
        if ((Object) this instanceof ServerPlayer player && player.isSprinting() && Desert.of(player.server).gift()) {
            info.cancel();
        }
    }
}
