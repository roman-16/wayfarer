package io.github.roman16.wayfarer.mixin;

import io.github.roman16.wayfarer.client.HeldLight;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.lambdaurora.lambdynlights.LambDynLights", remap = false)
abstract class LambHeldLightMixin {
    @Shadow
    public static int getLuminanceFromItemStack(ItemStack stack, boolean wet) {
        throw new AssertionError();
    }

    @Redirect(method = "getLivingEntityLuminanceFromItems", at = @At(value = "INVOKE",
            target = "Ldev/lambdaurora/lambdynlights/resource/item/ItemLightSources;getLuminance(Lnet/minecraft/world/item/ItemStack;Z)I"))
    private static int wayfarer$lightOfTheTown(@Coerce Object sources, ItemStack stack, boolean wet, LivingEntity holder) {
        return HeldLight.of(holder, stack, getLuminanceFromItemStack(stack, wet));
    }

    @Inject(method = "getLuminanceFrom", at = @At("RETURN"), cancellable = true)
    private static void wayfarer$gift(Entity entity, CallbackInfoReturnable<Integer> info) {
        info.setReturnValue(HeldLight.gift(entity, info.getReturnValue()));
    }
}
