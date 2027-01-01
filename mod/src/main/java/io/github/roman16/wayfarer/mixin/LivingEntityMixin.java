package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.snow.Snow;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Inject(method = "canFreeze", at = @At("HEAD"), cancellable = true)
    private void wayfarer$neverFreezes(CallbackInfoReturnable<Boolean> info) {
        if ((Object) this instanceof Player player && Snow.warms(player)) {
            info.setReturnValue(false);
        }
    }
}
