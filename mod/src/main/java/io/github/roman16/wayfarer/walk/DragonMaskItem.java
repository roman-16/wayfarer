package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.end.LastFight;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class DragonMaskItem extends Item implements Equipable {
    private static final Map<UUID, Fear> afraid = new HashMap<>();
    private static final double FLEE_PACE = 1.5;
    private static final int FLEE_BLOCKS = 16;
    private static final int FLEE_UP = 7;
    private static final int FLEE_WAYS = 8;
    private static final int RUNS_TICKS = 20;

    public DragonMaskItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE));
    }

    private record Fear(Mob mob, Vec3 from, long until) {}

    public record Roar() implements CustomPacketPayload {
        public static final Type<Roar> TYPE = new Type<>(Wayfarer.id("roar"));
        public static final StreamCodec<ByteBuf, Roar> STREAM_CODEC = StreamCodec.unit(new Roar());

        @Override
        public Type<Roar> type() {
            return TYPE;
        }
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return swapWithEquipmentSlot(this, level, player, hand);
    }

    public static void roar(Roar roar, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            roar(player);
        }
    }

    public static boolean ready(Player player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(Things.DRAGON_MASK.get()) && player.getMainHandItem().isEmpty() && !player.getCooldowns().isOnCooldown(Things.DRAGON_MASK.get());
    }

    public static void roar(ServerPlayer player) {
        if (!ready(player) || !player.isAlive() || player.isSpectator()) {
            return;
        }
        Balance.Mask balance = Balance.get().mask();
        ServerLevel level = player.serverLevel();
        player.getCooldowns().addCooldown(Things.DRAGON_MASK.get(), balance.restTicks());
        level.playSound(null, player.blockPosition(), Things.MASK_ROARS.get(), SoundSource.PLAYERS, 2, 1);
        Vec3 mouth = player.getEyePosition().add(player.getLookAngle().scale(0.8));
        level.sendParticles(ParticleTypes.LARGE_SMOKE, mouth.x, mouth.y, mouth.z, 16, 0.2, 0.1, 0.2, 0.05);
        LastFight.roars(player);
        long until = level.getGameTime() + balance.fearTicks();
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(balance.reachBlocks()), DragonMaskItem::fears)) {
            afraid.put(mob.getUUID(), new Fear(mob, player.position(), until));
            mob.setTarget(null);
            mob.goalSelector.getAvailableGoals().stream().filter(WrappedGoal::isRunning).forEach(WrappedGoal::stop);
            flee(mob, player.position());
        }
    }

    private static void flee(Mob mob, Vec3 from) {
        Vec3 straight = mob.position().add(mob.position().subtract(from).multiply(1, 0, 1).normalize().scale(FLEE_BLOCKS));
        Vec3 to = mob instanceof PathfinderMob walker
                ? Stream.generate(() -> DefaultRandomPos.getPosAway(walker, FLEE_BLOCKS, FLEE_UP, from)).limit(FLEE_WAYS).filter(Objects::nonNull).max(Comparator.comparingDouble(from::distanceToSqr)).orElse(straight) : straight;
        mob.getNavigation().moveTo(to.x, to.y, to.z, FLEE_PACE);
    }

    private static boolean fears(Mob mob) {
        return mob instanceof Enemy && !mob.getType().is(Tags.EntityTypes.BOSSES);
    }

    @SubscribeEvent
    static void runs(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % RUNS_TICKS == 0) {
            afraid.values().removeIf(fear -> !fear.mob().isAlive() || fear.until() < fear.mob().level().getGameTime());
            afraid.values().forEach(fear -> flee(fear.mob(), fear.from()));
        }
    }

    @SubscribeEvent
    static void dares(LivingChangeTargetEvent event) {
        long now = event.getEntity().level().getGameTime();
        Fear fear = afraid.get(event.getEntity().getUUID());
        if (event.getNewAboutToBeSetTarget() != null && fear != null && fear.until() > now) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        afraid.clear();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.dragon_mask.roar").withStyle(ChatFormatting.GRAY));
    }
}
