package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.desert.Desert;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @Inject(method = "hasEnoughFoodToStartSprinting", at = @At("HEAD"), cancellable = true)
    private void wayfarer$runOnAnEmptyStomach(CallbackInfoReturnable<Boolean> info) {
        if (Desert.known().gift()) {
            info.setReturnValue(true);
        }
    }
}
