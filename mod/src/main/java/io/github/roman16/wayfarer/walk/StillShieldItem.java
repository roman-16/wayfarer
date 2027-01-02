package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class StillShieldItem extends ShieldItem {
    private static final double FASTER = 1.1;

    public StillShieldItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE).component(DataComponents.UNBREAKABLE, new Unbreakable(false)));
    }

    private static boolean holds(LivingEntity who) {
        return who.isBlocking() && who.getUseItem().is(Things.STILL_SHIELD.get());
    }

    private static boolean faces(LivingEntity who, Vec3 from) {
        return from.subtract(who.position()).multiply(1, 0, 1).normalize().dot(who.getViewVector(1).multiply(1, 0, 1).normalize()) > 0;
    }

    @SubscribeEvent
    static void throwsBack(ProjectileImpactEvent event) {
        Projectile thrown = event.getProjectile();
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof LivingEntity who) || thrown.getOwner() == who || !holds(who) || !faces(who, thrown.position()) || !(who.level() instanceof ServerLevel level)) {
            return;
        }
        event.setCanceled(true);
        Entity from = thrown.getOwner();
        double speed = thrown.getDeltaMovement().length() * FASTER;
        Vec3 to = from == null ? thrown.getDeltaMovement().scale(-1) : from.getEyePosition().subtract(thrown.position());
        thrown.setOwner(who);
        if (thrown instanceof AbstractArrow arrow && !(thrown instanceof ThrownTrident)) {
            arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        }
        thrown.setDeltaMovement(to.normalize().add(0, 0.06, 0).scale(speed));
        thrown.hasImpulse = true;
        rings(level, who);
    }

    @SubscribeEvent
    static void strikesBack(LivingShieldBlockEvent event) {
        LivingEntity who = event.getEntity();
        if (!event.getBlocked() || !who.getUseItem().is(Things.STILL_SHIELD.get()) || !(who.level() instanceof ServerLevel level) || !(event.getDamageSource().getDirectEntity() instanceof LivingEntity attacker)) {
            return;
        }
        attacker.hurt(level.damageSources().thorns(who), event.getBlockedDamage() * (float) Balance.get().stillShield().share());
        Vec3 away = attacker.position().subtract(who.position()).multiply(1, 0, 1).normalize();
        attacker.knockback(Balance.get().stillShield().throwsBack(), -away.x, -away.z);
        rings(level, who);
    }

    private static void rings(ServerLevel level, LivingEntity who) {
        level.playSound(null, who.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5f, 0.8f);
        level.playSound(null, who.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.5f, 1.5f);
    }

    @Override
    public String getDescriptionId(ItemStack stack) {
        return getDescriptionId();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.still_shield.back").withStyle(ChatFormatting.GRAY));
    }
}
