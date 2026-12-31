package io.github.roman16.wayfarer.coast;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.ShardItem;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Shards;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Tide {
    private static final int CHECK_TICKS = 10;
    private static final int HOLDS_TICKS = 10;
    private static final int LOUD_TICKS = 30;
    private static final int SEEN_BLOCKS = 10;
    private static final int STEP_TICKS = 5;
    private static final int TICKS_A_SECOND = 20;
    private static final int TREMBLES_TICKS = 200;
    private static final long NEVER = -TREMBLES_TICKS;

    private static volatile Stands stands = Stands.NOWHERE;
    private static List<Column> columns;
    private static int next;
    private static long touched = NEVER;

    private Tide() {}

    private record Column(int x, int z, double turn) {}

    private record Stands(Hollow hollow, double fallen) {
        private static final Stands NOWHERE = new Stands(null, 1);

        boolean dry(BlockPos at) {
            return hollow != null && fallen < 1 && hollow.dry(at, fallen);
        }
    }

    public static boolean holdsBack(LevelAccessor level, BlockPos at) {
        return stands.hollow() != null && level instanceof ServerLevel server && server.dimension() == Level.OVERWORLD && stands.dry(at);
    }

    public static void touch(ServerLevel level, BlockPos at, Player by) {
        long now = level.getGameTime();
        if (now < touched + HOLDS_TICKS) {
            return;
        }
        if (now < touched + TREMBLES_TICKS) {
            touched = NEVER;
            take(level, at, by);
            return;
        }
        touched = now;
        level.playSound(null, at, Things.SEA_CREAKS.get(), SoundSource.BLOCKS, 3, 1.2f);
        Talks.narrate(level.getPlayers(player -> player.blockPosition().closerThan(at, Hollow.RADIUS)), "coast.wayfarer.trembles");
    }

    static void take(ServerLevel level, BlockPos at, Player by) {
        MinecraftServer server = level.getServer();
        Coast coast = Coast.of(server);
        if (coast.taken() || coast.hollow().isEmpty()) {
            return;
        }
        Hollow hollow = coast.hollow().get();
        coast.seeShard();
        Folk.hush(level, coast);
        Shards.grab(level, at, by, coast, Things.COAST_SHARD_IN_HAND.get());
        BlockPos fire = Harbour.cliffFire(level, hollow);
        Trip.of(server).moveFires(coast::sinks, fire);
        Talks.narrate(server, "coast.wayfarer.falls");
        level.playSound(null, at, Things.SEA_CREAKS.get(), SoundSource.BLOCKS, 6, 1);
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Coast coast = Coast.of(server);
        if (coast.hollow().isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Hollow hollow = coast.hollow().get();
        if (stands.hollow() != hollow || stands.fallen() != coast.fallen()) {
            stands = new Stands(hollow, coast.fallen());
        }
        if (coast.falling()) {
            fall(level, coast, hollow);
        }
        if (server.getTickCount() % CHECK_TICKS == 0 && coast.made()) {
            watch(level, coast, hollow);
        }
    }

    private static void fall(ServerLevel level, Coast coast, Hollow hollow) {
        if (level.getServer().getTickCount() % STEP_TICKS != 0) {
            return;
        }
        Harbour.hold(level, hollow);
        if (!Harbour.loaded(level, hollow)) {
            return;
        }
        if (columns == null) {
            columns = columns(hollow);
            next = 0;
        }
        coast.fall(coast.fallen() + STEP_TICKS / (double) (Balance.get().coast().fallSeconds() * TICKS_A_SECOND), level.getDayTime() / Level.TICKS_PER_DAY);
        stands = new Stands(hollow, coast.fallen());
        int from = next;
        while (next < columns.size() && columns.get(next).turn() <= coast.fallen()) {
            flood(level, hollow, columns.get(next++));
        }
        roar(level, hollow, columns.subList(from, next));
        if (coast.drowned()) {
            coast.show(level.getServer());
            Folk.ashore(level, coast, hollow);
        }
    }

    private static List<Column> columns(Hollow hollow) {
        BlockPos middle = hollow.middle();
        int reach = hollow.shore() + Hollow.RADIUS;
        List<Column> found = new ArrayList<>();
        for (int x = middle.getX() - reach; x <= middle.getX() + reach; x++) {
            for (int z = middle.getZ() - reach; z <= middle.getZ() + reach; z++) {
                if (hollow.holds(x + 0.5, z + 0.5)) {
                    found.add(new Column(x, z, hollow.turn(x + 0.5, z + 0.5)));
                }
            }
        }
        found.sort(Comparator.comparingDouble(Column::turn));
        return found;
    }

    private static void flood(ServerLevel level, Hollow hollow, Column column) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = hollow.middle().getY() - 1; y <= Hollow.SEA; y++) {
            at.set(column.x(), y, column.z());
            BlockState state = level.getBlockState(at);
            drown(state).ifPresent(wet -> {
                if (state.hasBlockEntity() && !wet.is(state.getBlock())) {
                    level.removeBlockEntity(at);
                }
                level.setBlock(at.immutable(), wet, Works.FLAGS);
            });
        }
    }

    static Optional<BlockState> drown(BlockState state) {
        if (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) {
            return Optional.of(state.setValue(CampfireBlock.LIT, false).setValue(BlockStateProperties.WATERLOGGED, true));
        }
        if (state.hasProperty(CandleBlock.LIT) && state.hasProperty(BlockStateProperties.WATERLOGGED)) {
            return Optional.of(state.setValue(CandleBlock.LIT, false).setValue(BlockStateProperties.WATERLOGGED, true));
        }
        if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
            return state.getValue(BlockStateProperties.WATERLOGGED) ? Optional.empty() : Optional.of(state.setValue(BlockStateProperties.WATERLOGGED, true));
        }
        boolean gives = state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty() || state.getBlock() instanceof CarpetBlock || state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) || state.is(Blocks.FIRE);
        return gives ? Optional.of(Blocks.WATER.defaultBlockState()) : Optional.empty();
    }

    private static void roar(ServerLevel level, Hollow hollow, List<Column> fresh) {
        if (fresh.isEmpty()) {
            return;
        }
        for (int each = 0; each < fresh.size(); each += Math.max(1, fresh.size() / 24)) {
            Column column = fresh.get(each);
            double y = hollow.middle().getY() + 1 + level.getRandom().nextInt(Hollow.SEA - hollow.middle().getY());
            level.sendParticles(ParticleTypes.SPLASH, column.x() + 0.5, y, column.z() + 0.5, 6, 0.4, 0.8, 0.4, 0.2);
            level.sendParticles(ParticleTypes.CLOUD, column.x() + 0.5, hollow.middle().getY() + 1.2, column.z() + 0.5, 1, 0.3, 0.1, 0.3, 0.02);
        }
        if (level.getServer().getTickCount() % LOUD_TICKS == 0) {
            Column column = fresh.getFirst();
            level.playSound(null, column.x(), hollow.middle().getY() + 4, column.z(), Things.SEA_FALLS.get(), SoundSource.BLOCKS, 4, 1);
        }
    }

    private static void watch(ServerLevel level, Coast coast, Hollow hollow) {
        BlockPos shard = Harbour.shard(hollow);
        if (!coast.done() && !coast.shardSeen() && level.getNearestPlayer(shard.getX(), shard.getY(), shard.getZ(), SEEN_BLOCKS, false) != null) {
            coast.seeShard();
        }
        if (coast.taken() && !coast.gift()) {
            boolean out = level.getPlayers(player -> player.isAlive() && player.getInventory().contains(Things.COAST_SHARD_IN_HAND.get()::in)
                    && (coast.drowned() || !hollow.holds(player.getX(), player.getZ()))).stream().findFirst().isPresent();
            if (out) {
                coast.give();
                coast.show(level.getServer());
            }
        }
        if (!coast.drowned() && level.isLoaded(hollow.middle())) {
            level.getEntitiesOfClass(WaterAnimal.class, new AABB(hollow.middle()).inflate(Hollow.RADIUS + 1, Hollow.SEA, Hollow.RADIUS + 1), animal -> !animal.isInWater() && hollow.dry(animal.blockPosition(), coast.fallen())).forEach(animal -> home(level, hollow, animal));
        }
    }

    private static void home(ServerLevel level, Hollow hollow, WaterAnimal animal) {
        Vec3 middle = Vec3.atBottomCenterOf(hollow.middle());
        Vec3 way = animal.position().subtract(middle).multiply(1, 0, 1).normalize();
        double reach = 1;
        while (hollow.holds(middle.x + way.x * reach, middle.z + way.z * reach) && reach < Hollow.RADIUS * 2) {
            reach++;
        }
        Vec3 to = middle.add(way.scale(reach + 1));
        BlockPos at = BlockPos.containing(to.x, Math.max(animal.getY(), hollow.middle().getY() + 3), to.z);
        if (level.getFluidState(at).isEmpty()) {
            animal.discard();
        } else {
            animal.teleportTo(to.x, at.getY(), to.z);
        }
    }

    @SubscribeEvent
    static void breathe(LivingBreatheEvent event) {
        if (event.getEntity() instanceof Player player && (player.level() instanceof ServerLevel level ? Coast.of(level.getServer()).gift() : Coast.known().gift())) {
            event.setCanBreathe(true);
        }
    }

    @SubscribeEvent
    static void keep(EntityJoinLevelEvent event) {
        ShardItem shard = Things.COAST_SHARD_IN_HAND.get();
        if (event.getEntity() instanceof ItemEntity item && !event.getLevel().isClientSide() && shard.in(item.getItem())) {
            item.setUnlimitedLifetime();
            item.setInvulnerable(true);
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        columns = null;
        next = 0;
        stands = Stands.NOWHERE;
        touched = NEVER;
    }
}
