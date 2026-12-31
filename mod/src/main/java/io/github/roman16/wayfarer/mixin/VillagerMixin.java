package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.walk.SealItem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
abstract class VillagerMixin {
    @Inject(method = "updateSpecialPrices", at = @At("TAIL"))
    private void wayfarer$seal(Player player, CallbackInfo info) {
        SealItem.lower(player, ((Villager) (Object) this).getOffers());
    }
}
