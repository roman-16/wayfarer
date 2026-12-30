package io.github.roman16.wayfarer.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.roman16.wayfarer.region.DesertClimate;
import io.github.roman16.wayfarer.region.DesertPlace;
import java.util.Optional;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RandomState.class)
abstract class RandomStateMixin implements DesertClimate.Laid {
    @Unique
    private DesertPlace wayfarer$place;

    @Override
    public void wayfarer$lay(DesertPlace place) {
        wayfarer$place = place;
    }

    @Override
    public Optional<DesertPlace> wayfarer$desert() {
        return Optional.ofNullable(wayfarer$place);
    }

    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/NoiseRouter;mapAll(Lnet/minecraft/world/level/levelgen/DensityFunction$Visitor;)Lnet/minecraft/world/level/levelgen/NoiseRouter;"))
    private NoiseRouter wayfarer$layTheDesert(NoiseRouter router) {
        return DesertClimate.lay(router, this);
    }
}
