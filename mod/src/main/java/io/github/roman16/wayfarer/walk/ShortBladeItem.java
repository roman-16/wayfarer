package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.property.Properties;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class ShortBladeItem extends Item {
    private static final double SPEED = -2;
    private static final int HELD_TICKS = 72000;
    private static final Map<UUID, Integer> ready = new HashMap<>();

    public ShortBladeItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE).component(DataComponents.UNBREAKABLE, new Unbreakable(false)).attributes(strikes()));
    }

    private static ItemAttributeModifiers strikes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, Balance.get().blades().damage() - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, SPEED, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build();
    }

    private static boolean both(LivingEntity holder) {
        return holder.getMainHandItem().is(Things.SHORT_BLADE.get()) && holder.getOffhandItem().is(Things.SHORT_BLADE.get());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack blade = player.getItemInHand(hand);
        if (hand == InteractionHand.MAIN_HAND || !both(player)) {
            return InteractionResultHolder.pass(blade);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(blade);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BLOCK;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity holder) {
        return HELD_TICKS;
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return ability == ItemAbilities.SHIELD_BLOCK || super.canPerformAction(stack, ability);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.short_blade.catches").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.wayfarer.short_blade.strikes").withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent
    static void catches(LivingShieldBlockEvent event) {
        if (event.getBlocked() && event.getEntity() instanceof ServerPlayer player && player.getUseItem().is(Things.SHORT_BLADE.get())) {
            ready.put(player.getUUID(), player.server.getTickCount() + Balance.get().blades().readyTicks());
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.8f, 1.6f);
            player.stopUsingItem();
            player.getCooldowns().addCooldown(Things.SHORT_BLADE.get(), Balance.get().blades().restTicks());
        }
    }

    @SubscribeEvent
    static void answers(LivingIncomingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof ServerPlayer player && both(player)) {
            Integer until = ready.remove(player.getUUID());
            if (until != null && player.server.getTickCount() <= until) {
                event.setAmount((float) (event.getAmount() * Balance.get().blades().answer()));
                LivingEntity struck = event.getEntity();
                player.serverLevel().sendParticles(ParticleTypes.CRIT, struck.getX(), struck.getY(0.6), struck.getZ(), 20, 0.3, 0.4, 0.3, 0.4);
                player.serverLevel().playSound(null, struck.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.2f, 0.8f);
            }
        }
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        ready.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        ready.clear();
    }
}
