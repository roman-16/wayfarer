package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.client.Silence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "circuitlord.reactivemusic.PlayerThread", remap = false)
abstract class ReactiveMusicMixin {
    @ModifyArg(method = "processRealGain", at = @At(value = "INVOKE", target = "Lrm_javazoom/jl/player/JavaSoundAudioDevice;setGain(F)V"))
    private float wayfarer$fallSilent(float decibels) {
        return Silence.quieter(decibels);
    }
}
