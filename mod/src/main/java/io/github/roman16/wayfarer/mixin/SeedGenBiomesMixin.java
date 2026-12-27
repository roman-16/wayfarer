package io.github.roman16.wayfarer.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Registry;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "mobius.seedrenderer.dh.SeedWorldGenerator", remap = false)
abstract class SeedGenBiomesMixin {
    @Inject(method = "renderBiomes", at = @At("HEAD"), cancellable = true)
    private void wayfarer$singleplayerKeepsTheServersBiomes(CallbackInfoReturnable<Registry<Biome>> info) {
        if (Minecraft.getInstance().hasSingleplayerServer()) {
            info.setReturnValue(null);
        }
    }
}
