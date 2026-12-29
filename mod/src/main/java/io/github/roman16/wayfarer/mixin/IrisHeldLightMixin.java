package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.client.HeldLight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.IdMapUniforms$HeldItemSupplier", remap = false)
abstract class IrisHeldLightMixin {
    @Shadow
    @Final
    private InteractionHand hand;
    @Shadow
    private int lightValue;

    @Inject(method = "update", at = @At("RETURN"))
    private void wayfarer$lightOfTheTown(CallbackInfo info) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            int held = HeldLight.shaded(player, player.getItemInHand(hand), lightValue);
            lightValue = hand == InteractionHand.OFF_HAND ? HeldLight.shadedGift(held) : held;
        }
    }
}
