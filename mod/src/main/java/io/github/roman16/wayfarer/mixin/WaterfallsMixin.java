package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.coast.Coast;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "einstein.subtle_effects.ticking.tickers.WaterfallTicker", remap = false)
abstract class WaterfallsMixin {
    @Inject(method = "trySpawn", at = @At("HEAD"), cancellable = true)
    private static void wayfarer$noMistAtTheWall(Level level, FluidState fluid, BlockPos at, CallbackInfo info) {
        if (Coast.known().stands().filter(hollow -> hollow.near(at, 0)).isPresent()) {
            info.cancel();
        }
    }
}
