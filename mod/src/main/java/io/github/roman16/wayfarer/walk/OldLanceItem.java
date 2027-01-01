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
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class OldLanceItem extends Item {
    private static final double EASES = 0.25;
    private static final double GALLOP = 0.35;
    private static final double REACH = 1.5;
    private static final double SPEED = -2.9;
    private static final Map<UUID, Ride> rides = new HashMap<>();

    public OldLanceItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE).component(DataComponents.UNBREAKABLE, new Unbreakable(false)).attributes(strikes()));
    }

    private record Ride(Vec3 at, double speed) {}

    private static ItemAttributeModifiers strikes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, Balance.get().lance().damage() - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, SPEED, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(Wayfarer.id("lance_reach"), REACH, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build();
    }

    static double gallops(ServerPlayer player) {
        Ride ride = rides.get(player.getUUID());
        return ride == null ? 0 : Math.min(1, ride.speed() / GALLOP);
    }

    @SubscribeEvent
    static void rides(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.getVehicle() == null || !player.getMainHandItem().is(Things.OLD_LANCE.get())) {
            rides.remove(player.getUUID());
            return;
        }
        rides.merge(player.getUUID(), new Ride(player.position(), 0), (last, now) -> new Ride(now.at(), last.speed() + (now.at().subtract(last.at()).horizontalDistance() - last.speed()) * EASES));
    }

    @SubscribeEvent
    static void strikes(LivingIncomingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof ServerPlayer player && player.getMainHandItem().is(Things.OLD_LANCE.get())) {
            double gallops = gallops(player);
            event.setAmount((float) (event.getAmount() * (1 + gallops * (Balance.get().lance().gallop() - 1))));
            if (gallops > 0.5) {
                LivingEntity struck = event.getEntity();
                struck.knockback(1.2 * gallops, player.getX() - struck.getX(), player.getZ() - struck.getZ());
                player.serverLevel().sendParticles(ParticleTypes.CRIT, struck.getX(), struck.getY(0.6), struck.getZ(), 16, 0.3, 0.4, 0.3, 0.4);
                player.serverLevel().playSound(null, struck.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.2f, 0.7f);
            }
        }
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.old_lance.gallop").withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        rides.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        rides.clear();
    }
}
