package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.client.FestivalNight;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @Inject(method = "tickTime", at = @At("HEAD"))
    private void wayfarer$countTheRealTime(CallbackInfo info) {
        FestivalNight.stepOutside(true);
    }

    @Inject(method = "tickTime", at = @At("RETURN"))
    private void wayfarer$comeBack(CallbackInfo info) {
        FestivalNight.stepOutside(false);
    }
}
