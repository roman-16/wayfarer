package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.client.Movers;
import io.github.roman16.wayfarer.gift.Motions.Motion;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
abstract class PlayerRendererMixin {
    @Inject(method = "getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"), cancellable = true)
    private void wayfarer$sitsOnTheGround(AbstractClientPlayer player, float partial, CallbackInfoReturnable<Vec3> info) {
        if (Movers.does(player, Motion.SLIDES)) {
            info.setReturnValue(new Vec3(0, -0.6, 0));
        }
    }
}
