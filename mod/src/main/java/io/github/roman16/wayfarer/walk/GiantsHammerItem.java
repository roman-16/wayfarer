package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class GiantsHammerItem extends Item {
    private static final double SPEED = -3.2;
    private static final float FULL = 0.9f;

    public GiantsHammerItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE).component(DataComponents.UNBREAKABLE, new Unbreakable(false)).attributes(strikes()));
    }

    private static ItemAttributeModifiers strikes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, Balance.get().hammer().damage() - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, SPEED, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build();
    }

    @SubscribeEvent
    static void swings(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level) || !player.getMainHandItem().is(Things.GIANTS_HAMMER.get()) || player.getAttackStrengthScale(0.5f) < FULL) {
            return;
        }
        Balance.Hammer balance = Balance.get().hammer();
        Vec3 at = event.getTarget().position();
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, balance.wide() * 2, balance.wide() * 2, balance.wide() * 2), other -> other != player && other.isAlive() && (other instanceof Enemy || other == event.getTarget() || other instanceof Mob mob && mob.getTarget() instanceof Player))) {
            Vec3 away = other.position().subtract(player.position()).multiply(1, 0, 1).normalize();
            double held = 1 - other.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            other.setDeltaMovement(away.x * balance.throwsBack() * held, 0.5 * held, away.z * balance.throwsBack() * held);
            other.hurtMarked = true;
        }
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 1, 0.8f);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.giants_hammer.throws").withStyle(ChatFormatting.GRAY));
    }
}
