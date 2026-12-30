package io.github.roman16.wayfarer.mixin;

import com.seibel.distanthorizons.core.level.AbstractDhServerLevel;
import io.github.roman16.wayfarer.desert.Inside;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(value = AbstractDhServerLevel.class, remap = false)
abstract class FarViewIdleMixin {
    @Inject(method = "shouldDoWorldGen", at = @At("HEAD"), cancellable = true)
    private void wayfarer$noFarViewInTheWorm(CallbackInfoReturnable<Boolean> info) {
        if (((AbstractDhServerLevel) (Object) this).getServerLevelWrapper().getWrappedMcObject() instanceof Level level && level.dimension() == Inside.LEVEL) {
            info.setReturnValue(false);
        }
    }
}
