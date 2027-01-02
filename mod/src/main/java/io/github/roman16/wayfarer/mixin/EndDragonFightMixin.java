package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.dragon.Bones;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EndDragonFight.class)
abstract class EndDragonFightMixin {
    @Shadow
    private boolean dragonKilled;

    @Shadow
    @Final
    private ServerLevel level;

    @Shadow
    private BlockPos portalLocation;

    @Shadow
    private boolean previouslyKilled;

    @Shadow
    private void spawnExitPortal(boolean active) {}

    @Shadow
    private void spawnNewGateway() {}

    @Inject(method = "findOrCreateDragon", at = @At("HEAD"), cancellable = true)
    private void wayfarer$liesInBones(CallbackInfo info) {
        dragonKilled = true;
        previouslyKilled = true;
        spawnExitPortal(true);
        spawnNewGateway();
        Bones.lie(level, portalLocation);
        info.cancel();
    }

    @Inject(method = "tryRespawn", at = @At("HEAD"), cancellable = true)
    private void wayfarer$staysDead(CallbackInfo info) {
        info.cancel();
    }
}
