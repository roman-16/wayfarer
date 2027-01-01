package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Castle;
import io.github.roman16.wayfarer.coast.Coast;
import io.github.roman16.wayfarer.town.Forest;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Campfires {
    private static final int LEVELS = 2;
    private static final int SEARCH = 4;
    private static final int TICKS_A_SECOND = 20;
    private static final Map<UUID, Integer> resting = new HashMap<>();

    private Campfires() {}

    public static Optional<Vec3> beside(ServerLevel level, BlockPos fire) {
        for (int ring = 1; ring <= SEARCH; ring++) {
            for (int dy : new int[] {0, 1, -1, 2, -2}) {
                for (int dx = -ring; dx <= ring; dx++) {
                    for (int dz = -ring; dz <= ring; dz++) {
                        BlockPos feet = fire.offset(dx, dy, dz);
                        if (Math.max(Math.abs(dx), Math.abs(dz)) == ring && stands(level, feet)) {
                            return Optional.of(Vec3.atBottomCenterOf(feet));
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static boolean stands(ServerLevel level, BlockPos feet) {
        return level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP) && free(level, feet) && free(level, feet.above());
    }

    private static boolean free(ServerLevel level, BlockPos at) {
        BlockState state = level.getBlockState(at);
        return state.getCollisionShape(level, at).isEmpty() && state.getFluidState().isEmpty() && !CampfireBlock.isLitCampfire(state);
    }

    public static Optional<BlockPos> last(ServerPlayer player) {
        return Trip.of(player.server).fire(player.getUUID());
    }

    public static Optional<BlockPos> near(ServerPlayer player) {
        int reach = Balance.get().trip().campfireBlocks();
        return BlockPos.findClosestMatch(player.blockPosition(), reach, LEVELS, at -> CampfireBlock.isLitCampfire(player.level().getBlockState(at)) && !Castle.of(player.server).indoors(at));
    }

    private static void rest(ServerPlayer player, BlockPos fire) {
        Trip trip = Trip.of(player.server);
        if (!Castle.of(player.server).indoors(fire) && !Forest.of(player.server).seen().dark(fire) && !Coast.of(player.server).sinks(fire) && trip.fire(player.getUUID()).filter(fire::equals).isEmpty()) {
            trip.fire(player.getUUID(), fire);
            player.displayClientMessage(Component.translatable("campfire.wayfarer.wake"), true);
        }
    }

    @SubscribeEvent
    static void light(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level().dimension() == Level.OVERWORLD && CampfireBlock.isLitCampfire(event.getPlacedBlock())) {
            rest(player, event.getPos());
        }
    }

    @SubscribeEvent
    static void kindle(BlockEvent.BlockToolModificationEvent event) {
        if (!event.isSimulated() && event.getItemAbility() == ItemAbilities.FIRESTARTER_LIGHT && event.getPlayer() instanceof ServerPlayer player
                && player.level().dimension() == Level.OVERWORLD && CampfireBlock.canLight(event.getState())) {
            rest(player, event.getPos());
        }
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % TICKS_A_SECOND != 0 || player.level().dimension() != Level.OVERWORLD
                || !player.isAlive() || player.isSpectator()) {
            return;
        }
        Optional<BlockPos> fire = near(player);
        int seconds = fire.isPresent() ? resting.merge(player.getUUID(), 1, Integer::sum) : 0;
        if (fire.isEmpty()) {
            resting.remove(player.getUUID());
        } else if (seconds >= Balance.get().trip().campfireSeconds()) {
            rest(player, fire.get());
            Company.sit(player, fire.get());
        }
    }

    @SubscribeEvent
    static void wake(PlayerRespawnPositionEvent event) {
        if (event.isFromEndFight() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel level = player.server.overworld();
        Trip.of(player.server).fire(player.getUUID()).flatMap(fire -> beside(level, fire))
                .ifPresent(at -> event.setDimensionTransition(new DimensionTransition(level, at, Vec3.ZERO, player.getYRot(), 0, DimensionTransition.DO_NOTHING)));
    }

    @SubscribeEvent
    static void fall(LivingDropsEvent event) {
        if (event.getEntity() instanceof ServerPlayer) {
            event.getDrops().forEach(ItemEntity::setUnlimitedLifetime);
        }
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        resting.remove(event.getEntity().getUUID());
    }
}
