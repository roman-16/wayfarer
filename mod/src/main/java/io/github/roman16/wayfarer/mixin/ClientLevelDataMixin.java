package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.client.FestivalNight;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.ClientLevelData.class)
abstract class ClientLevelDataMixin {
    @Inject(method = "getDayTime", at = @At("RETURN"), cancellable = true)
    private void wayfarer$festivalNight(CallbackInfoReturnable<Long> info) {
        info.setReturnValue(FestivalNight.time(info.getReturnValue()));
    }
}
