package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.client.Darkness;
import io.github.roman16.wayfarer.desert.Inside;
import io.github.roman16.wayfarer.gift.Flight;
import io.github.roman16.wayfarer.town.Forest;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.yungnickyoung.minecraft.travelerstitles.render.TitleRenderManager", remap = false)
abstract class TravelersTitlesMixin {
    @Inject(method = "updateBiomeTitle", at = @At("HEAD"), cancellable = true)
    private void wayfarer$noTitleInTheDark(Level level, BlockPos at, Player player, boolean shown, CallbackInfo info) {
        if (Darkness.fallen() || Flight.flies(player) || level.dimension() == Inside.LEVEL || level.dimension() == Level.OVERWORLD && Forest.known().dark(at)) {
            info.cancel();
        }
    }
}
