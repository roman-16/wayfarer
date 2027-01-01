package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.client.Movers;
import io.github.roman16.wayfarer.gift.Motions.Motion;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin<T extends LivingEntity> extends HumanoidModel<T> {
    private PlayerModelMixin(ModelPart root) {
        super(root);
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void wayfarer$sits(T entity, float swing, float swung, float age, float yaw, float pitch, CallbackInfo info) {
        if (entity instanceof AbstractClientPlayer player && Movers.does(player, Motion.SLIDES)) {
            crouching = false;
            riding = true;
        }
    }
}
