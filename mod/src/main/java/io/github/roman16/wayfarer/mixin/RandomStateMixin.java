package io.github.roman16.wayfarer.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.roman16.wayfarer.region.Layout;
import io.github.roman16.wayfarer.region.RegionClimate;
import java.util.Optional;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RandomState.class)
abstract class RandomStateMixin implements RegionClimate.Laid {
    @Unique
    private Layout wayfarer$layout;

    @Override
    public void wayfarer$lay(Layout layout) {
        wayfarer$layout = layout;
    }

    @Override
    public Optional<Layout> wayfarer$layout() {
        return Optional.ofNullable(wayfarer$layout);
    }

    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/NoiseRouter;mapAll(Lnet/minecraft/world/level/levelgen/DensityFunction$Visitor;)Lnet/minecraft/world/level/levelgen/NoiseRouter;"))
    private NoiseRouter wayfarer$layTheRegions(NoiseRouter router) {
        return RegionClimate.lay(router, this);
    }
}
