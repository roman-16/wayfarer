package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Knight;
import io.github.roman16.wayfarer.people.Rider;
import io.github.roman16.wayfarer.walk.DrownedKing;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class LongswordItem extends SwordItem {
    private static final double ARC_DEGREES = 80;
    private static final double REACH = 3.5;
    private static final float FULL = 0.9f;
    private static final float SPEED = -2.8f;
    private static final int DAMAGE = 5;

    public LongswordItem(Item.Properties properties) {
        super(Tiers.NETHERITE, properties.rarity(Rarity.RARE).attributes(SwordItem.createAttributes(Tiers.IRON, DAMAGE, SPEED)));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.longsword.swing").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return ability != ItemAbilities.SWORD_SWEEP && super.canPerformAction(stack, ability);
    }

    @SubscribeEvent
    static void swing(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || !player.getMainHandItem().is(Things.LONGSWORD.get()) || player.getAttackStrengthScale(0.5f) < FULL) {
            return;
        }
        float damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        for (LivingEntity other : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(REACH, 1, REACH))) {
            boolean hostile = other instanceof Enemy || other instanceof DrownedKing || other instanceof Knight || other instanceof Rider || other instanceof Mob mob && mob.getTarget() instanceof Player;
            if (hostile && other != event.getTarget() && other.distanceToSqr(player) <= REACH * REACH
                    && Mth.degreesDifferenceAbs(Compasses.yaw(player.position(), other.position()), player.getYRot()) <= ARC_DEGREES) {
                other.hurt(player.damageSources().playerAttack(player), damage);
                other.knockback(0.4, player.getX() - other.getX(), player.getZ() - other.getZ());
            }
        }
        player.sweepAttack();
    }
}
