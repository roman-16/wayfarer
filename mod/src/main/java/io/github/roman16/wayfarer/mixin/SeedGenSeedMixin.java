package io.github.roman16.wayfarer.mixin;

import dev.worldgen.lithostitched.api.registry.LithostitchedRegistries;
import dev.worldgen.lithostitched.impl.LithostitchedInternalHooks;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "mobius.seedrenderer.dh.WorldBasis", remap = false)
abstract class SeedGenSeedMixin {
    @Inject(method = "fromSeed", at = @At("HEAD"))
    private static void wayfarer$seedAsTheServerDoes(ResourceKey<Level> dimension, long seed, ResourceLocation worldType, CallbackInfoReturnable<?> info) {
        RegistryAccess copy = wayfarer$copy();
        if (copy == null) {
            return;
        }
        LithostitchedInternalHooks.WORLD_SEED = seed;
        copy.lookupOrThrow(LithostitchedRegistries.FAST_NOISE_CONFIG).listElements().forEach(config -> config.value().bind(seed));
    }

    private static RegistryAccess wayfarer$copy() {
        try {
            return (RegistryAccess) Class.forName("mobius.seedrenderer.dh.ClientWorldgen").getMethod("get").invoke(null);
        } catch (ReflectiveOperationException missing) {
            throw new IllegalStateException("SeedGen's worldgen failed: " + missing, missing);
        }
    }
}
