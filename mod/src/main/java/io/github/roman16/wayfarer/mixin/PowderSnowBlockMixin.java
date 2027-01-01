package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.snow.Snow;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.PowderSnowBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PowderSnowBlock.class)
abstract class PowderSnowBlockMixin {
    @Inject(method = "canEntityWalkOnPowderSnow", at = @At("HEAD"), cancellable = true)
    private static void wayfarer$walksOnDeepSnow(Entity entity, CallbackInfoReturnable<Boolean> info) {
        if (entity instanceof Player player && Snow.warms(player)) {
            info.setReturnValue(true);
        }
    }
}
