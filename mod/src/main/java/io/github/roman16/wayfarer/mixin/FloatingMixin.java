package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.jungle.Rope;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class FloatingMixin implements Rope.Floating {
    @Shadow
    private int aboveGroundTickCount;

    @Override
    public void wayfarer$held() {
        aboveGroundTickCount = 0;
    }
}
