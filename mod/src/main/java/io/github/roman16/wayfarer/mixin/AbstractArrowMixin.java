package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.walk.HerBowItem;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(AbstractArrow.class)
abstract class AbstractArrowMixin implements HerBowItem.Piercing {
    @Shadow
    private void setPierceLevel(byte through) {}

    @Override
    public void wayfarer$pierce(byte through) {
        setPierceLevel(through);
    }
}
