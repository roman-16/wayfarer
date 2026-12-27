package io.github.roman16.wayfarer.mixin;

import dev.worldgen.lithostitched.impl.worldgen.modifier.ModifierManager;
import dev.worldgen.lithostitched.worldgen.surface.SurfaceRuleManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.dimension.LevelStem;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "mobius.seedrenderer.dh.ClientWorldgen", remap = false)
abstract class SeedGenWorldgenMixin {
    @Shadow
    private static volatile Registry<LevelStem> stems;

    @Inject(method = "attempt", at = @At("RETURN"))
    private static void wayfarer$asTheServerBuildsIt(boolean withMods, boolean wholeSet, CallbackInfoReturnable<RegistryAccess.Frozen> info) {
        RegistryAccess.Frozen copy = info.getReturnValue();
        if (copy == null || stems == null) {
            return;
        }
        List<Registry<?>> registries = new ArrayList<>();
        copy.registries().forEach(entry -> registries.add(entry.value()));
        registries.add(stems);
        RegistryAccess withDimensions = new RegistryAccess.ImmutableRegistryAccess(registries);
        ModifierManager.applyModifiers(withDimensions, stems);
        SurfaceRuleManager.applySurfaceRules(withDimensions, stems);
        List<BiomeModifier> modifiers = copy.registryOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS).holders().map(Holder::value).toList();
        copy.registryOrThrow(Registries.BIOME).holders().forEach(biome -> biome.value().modifiableBiomeInfo().applyBiomeModifiers(biome, modifiers, copy));
    }
}
