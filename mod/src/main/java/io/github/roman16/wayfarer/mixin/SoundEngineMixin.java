package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.client.Silence;
import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
    @Shadow
    @Final
    private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;

    @Shadow
    private float calculateVolume(SoundInstance sound) {
        throw new AssertionError();
    }

    @Shadow
    private float calculateVolume(float volume, SoundSource source) {
        throw new AssertionError();
    }

    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"), cancellable = true)
    private void wayfarer$quieten(SoundInstance sound, CallbackInfoReturnable<Float> info) {
        info.setReturnValue(info.getReturnValue() * Silence.of(sound));
    }

    @Redirect(method = "play", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(FLnet/minecraft/sounds/SoundSource;)F"))
    private float wayfarer$startQuietly(SoundEngine engine, float volume, SoundSource source, SoundInstance sound) {
        return calculateVolume(volume, source) * Silence.of(sound);
    }

    @Inject(method = "tickNonPaused", at = @At("TAIL"))
    private void wayfarer$fade(CallbackInfo info) {
        if (Silence.changing()) {
            instanceToChannel.forEach((sound, handle) -> {
                float volume = calculateVolume(sound);
                handle.execute(channel -> channel.setVolume(volume));
            });
        }
    }
}
