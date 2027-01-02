package io.github.roman16.wayfarer.town;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.mountain.Library;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Holes;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Escape {
    private static final ResourceKey<DamageType> GONE = ResourceKey.create(Registries.DAMAGE_TYPE, Wayfarer.id("nothing"));
    private static final int EATEN = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int EDGE_BLOCKS = 24;
    private static final int HALVES = 2;
    private static final int LOOK_TICKS = 10;
    private static final int HELD_CHUNKS = 7;
    private static final TicketType<ChunkPos> TICKET = TicketType.create("wayfarer_town", Comparator.comparingLong(ChunkPos::toLong), 100);
    private static final int TICKS_A_SECOND = 20;
    private static final int WARN_BLOCKS = 2;
    private static final int WARN_TICKS = 200;
    private static final Map<UUID, Integer> warned = new HashMap<>();
    private static Optional<BlockPos> edge = Optional.empty();
    private static int half;
    private static int rest;
    private static boolean still = true;

    private Escape() {}

    public static void begin(ServerLevel level) {
        Forest forest = Forest.of(level.getServer());
        forest.site().ifPresent(site -> {
            forest.rise(site.box().minY());
            rest = Balance.get().town().floorSeconds().getFirst() * TICKS_A_SECOND;
            half = 0;
            still = false;
        });
    }

    static void rest(int ticks) {
        rest = ticks;
    }

    private static List<ServerPlayer> inside(ServerLevel level, Town.Way way) {
        return level.getPlayers(player -> player.isAlive() && !player.isSpectator() && way.dark(player.blockPosition()));
    }

    private static boolean loaded(ServerLevel level, BoundingBox box) {
        return IntStream.rangeClosed(SectionPos.blockToSectionCoord(box.minX()), SectionPos.blockToSectionCoord(box.maxX()))
                .allMatch(x -> IntStream.rangeClosed(SectionPos.blockToSectionCoord(box.minZ()), SectionPos.blockToSectionCoord(box.maxZ())).allMatch(z -> level.getChunkSource().getChunkNow(x, z) != null));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        Forest forest = Forest.of(server);
        for (ServerPlayer player : level.getPlayers(player -> player.isAlive() && !player.isSpectator())) {
            touch(level, player);
        }
        forest.way().ifPresent(way -> {
            if (server.getTickCount() % LOOK_TICKS == 0) {
                lie(level, forest, way);
            }
            rise(level, forest, way);
        });
    }

    private static void rise(ServerLevel level, Forest forest, Town.Way way) {
        if (!forest.rising() || forest.risen() >= way.top()) {
            return;
        }
        boolean carriedOut = forest.gift();
        if (!carriedOut && (forest.shardLies() || inside(level, way).isEmpty())) {
            still = true;
            return;
        }
        if (level.getServer().getTickCount() % TICKS_A_SECOND == 0) {
            ChunkPos middle = new ChunkPos(way.site().middle());
            level.getChunkSource().addRegionTicket(TICKET, middle, HELD_CHUNKS, middle);
        }
        if (!way.boxes().stream().allMatch(box -> loaded(level, box))) {
            return;
        }
        if (still) {
            still = false;
            rest = restAfter(way, forest.risen());
        }
        if (rest > 0) {
            rest--;
            return;
        }
        int y = forest.risen();
        if (half == 0 && starts(way, y)) {
            level.playSound(null, way.site().middle().atY(y), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 8, 0.5f);
        }
        eat(level, way, y, half);
        half = (half + 1) % HALVES;
        if (half == 0) {
            forest.rise(y + 1);
            edge = Optional.empty();
            rest = restAfter(way, y + 1);
            if (y == way.bottom()) {
                Talks.narrate(inside(level, way), "town.wayfarer.gone");
            }
        }
    }

    private static boolean starts(Town.Way way, int y) {
        int above = y - way.site().middle().getY();
        return y == way.bottom() || above <= 0 && above > -Town.PITCH * (Town.FLOORS - 1) && Math.floorMod(above, Town.PITCH) == 0;
    }

    private static int restAfter(Town.Way way, int next) {
        int above = next - way.site().middle().getY();
        if (above >= Town.PITCH) {
            return Balance.get().town().wellTicksPerBlock() - HALVES;
        }
        return starts(way, next) ? Balance.get().town().floorSeconds().get(Town.FLOORS - way.site().floor(next)) * TICKS_A_SECOND : 0;
    }

    private static void eat(ServerLevel level, Town.Way way, int y, int part) {
        BlockState nothing = Things.NOTHING.get().defaultBlockState();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (BoundingBox box : way.boxes()) {
            if (y < box.minY() || y > box.maxY()) {
                continue;
            }
            int middle = (box.minX() + box.maxX()) / 2;
            for (int x = part == 0 ? box.minX() : middle + 1; x <= (part == 0 ? middle : box.maxX()); x++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    at.set(x, y, z);
                    BlockState state = level.getBlockState(at);
                    if (state.hasBlockEntity()) {
                        empty(level, at.immutable(), state);
                    }
                    level.setBlock(at, nothing, EATEN);
                }
            }
            if (part == HALVES - 1) {
                level.getEntities((Entity) null, new AABB(box.minX(), way.bottom(), box.minZ(), box.maxX() + 1.0, y + 1.0, box.maxZ() + 1.0), entity -> !(entity instanceof Player))
                        .forEach(entity -> swallow(level, entity));
            }
        }
    }

    private static void empty(ServerLevel level, BlockPos at, BlockState state) {
        BlockEntity holder = level.getBlockEntity(at);
        boolean unopened = holder instanceof RandomizableContainer container && container.getLootTable() != null;
        boolean brought = !List.of(Wayfarer.MODID, ResourceLocation.DEFAULT_NAMESPACE).contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace());
        if (!unopened && holder != null && (brought || holds(level, at, state, holder))) {
            Block.dropResources(state, level, at, holder);
            Tents.packed(holder).ifPresent(tent -> Block.popResource(level, at, tent));
        } else {
            level.removeBlockEntity(at);
        }
    }

    private static boolean holds(ServerLevel level, BlockPos at, BlockState state, BlockEntity holder) {
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, at, state, holder, null);
        return items != null && IntStream.range(0, items.getSlots()).anyMatch(slot -> !items.getStackInSlot(slot).isEmpty());
    }

    private static boolean gone(ServerLevel level, Vec3 at) {
        return level.getBlockState(BlockPos.containing(at)).is(Things.NOTHING.get());
    }

    private static void touch(ServerLevel level, ServerPlayer player) {
        if (gone(level, player.position().add(0, 0.1, 0)) || gone(level, player.getEyePosition())) {
            if (!player.isCreative()) {
                player.hurt(level.damageSources().source(GONE), Float.MAX_VALUE);
            }
            return;
        }
        int until = warned.getOrDefault(player.getUUID(), 0);
        if (player.tickCount % LOOK_TICKS == 0 && (player.tickCount > until || player.tickCount < until - WARN_TICKS) && near(level, player.blockPosition())) {
            warned.put(player.getUUID(), player.tickCount + WARN_TICKS);
            player.displayClientMessage(Component.translatable("town.wayfarer.nothing"), true);
        }
    }

    private static boolean near(ServerLevel level, BlockPos feet) {
        return Direction.Plane.HORIZONTAL.stream().anyMatch(way -> IntStream.rangeClosed(1, WARN_BLOCKS).anyMatch(out -> IntStream.rangeClosed(-1, 1)
                .anyMatch(up -> level.getBlockState(feet.relative(way, out).above(up)).is(Things.NOTHING.get()))));
    }

    static void swallow(ServerLevel level, Entity entity) {
        if (entity instanceof Player || !gone(level, entity.position().add(0, 0.1, 0))) {
            return;
        }
        if (entity instanceof HangingEntity picture) {
            picture.dropItem(null);
            picture.discard();
        } else if (lost(entity)) {
            if (entity instanceof Mob mob) {
                mob.dropPreservedEquipment();
            }
            entity.discard();
        } else {
            entity.setDeltaMovement(Vec3.ZERO);
            Vec3 at = edge(level, entity.blockPosition());
            entity.teleportTo(at.x, at.y, at.z);
            if (entity instanceof ItemEntity item) {
                item.setUnlimitedLifetime();
            }
        }
    }

    private static boolean lost(Entity entity) {
        if (entity instanceof Mob mob) {
            boolean tame = mob instanceof TamableAnimal pet && pet.isTame() || mob instanceof AbstractHorse horse && horse.isTamed();
            return !tame && !mob.hasCustomName() && !mob.isLeashed();
        }
        return entity instanceof Projectile && !(entity instanceof ThrownTrident);
    }

    private static boolean stands(ServerLevel level, BlockPos feet) {
        return level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP) && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty() && !level.getBlockState(feet).is(Things.NOTHING.get())
                && level.getFluidState(feet).isEmpty();
    }

    static Vec3 edge(ServerLevel level, BlockPos from) {
        if (edge.filter(at -> stands(level, at) && at.closerThan(from, EDGE_BLOCKS)).isEmpty()) {
            edge = Optional.of(find(level, from));
        }
        return Vec3.atBottomCenterOf(edge.orElse(from));
    }

    private static BlockPos find(ServerLevel level, BlockPos from) {
        Optional<BlockPos> other = Holes.edge(level, from).or(() -> Library.edge(level, from));
        if (other.isPresent()) {
            return other.get();
        }
        Forest forest = Forest.of(level.getServer());
        Optional<Town.Way> way = forest.way();
        int rim = way.map(town -> town.site().middle().getY()).orElse(from.getY());
        int risen = forest.rising() ? forest.risen() : Integer.MIN_VALUE;
        Stream<Integer> floors = way.stream().flatMap(town -> IntStream.rangeClosed(0, Town.FLOORS - 1).mapToObj(floor -> rim - Town.PITCH * floor)).filter(floor -> floor >= risen && floor > from.getY() - Town.PITCH)
                .sorted();
        return floors.flatMap(floor -> level(level, from, floor + 1).stream()).findFirst().or(() -> way.flatMap(town -> stairs(level, town, Math.max(risen, rim)))).orElseGet(() -> level(level, from, from.getY()).orElse(from));
    }

    private static Optional<BlockPos> level(ServerLevel level, BlockPos from, int y) {
        return BlockPos.betweenClosedStream(from.getX() - EDGE_BLOCKS, y, from.getZ() - EDGE_BLOCKS, from.getX() + EDGE_BLOCKS, y, from.getZ() + EDGE_BLOCKS)
                .filter(at -> level.isLoaded(at) && stands(level, at)).map(BlockPos::immutable).min(Comparator.comparingDouble(at -> at.distSqr(from)));
    }

    private static Optional<BlockPos> stairs(ServerLevel level, Town.Way way, int above) {
        BoundingBox well = way.well();
        return BlockPos.betweenClosedStream(well.minX(), Math.min(above + 1, way.top() + 1), well.minZ(), well.maxX(), way.top() + 1, well.maxZ()).filter(at -> stands(level, at)).map(BlockPos::immutable)
                .min(Comparator.comparingInt(BlockPos::getY));
    }

    private static boolean shard(ItemEntity item) {
        return Things.FOREST_SHARD_IN_HAND.get().in(item.getItem());
    }

    private static void lie(ServerLevel level, Forest forest, Town.Way way) {
        if (forest.shard() != Region.Shard.TAKEN) {
            return;
        }
        Optional<BlockPos> lying = Optional.empty();
        if (level.getPlayers(player -> player.getInventory().contains(Things.FOREST_SHARD_IN_HAND.get()::in)).isEmpty()) {
            lying = way.boxes().stream().flatMap(box -> level.getEntitiesOfClass(ItemEntity.class, AABB.of(box).inflate(1), Escape::shard).stream()).findFirst().map(Entity::blockPosition)
                    .filter(at -> level.isEmptyBlock(at) || level.getBlockState(at).is(Blocks.LIGHT));
        } else {
            forest.shardLies(false);
        }
        if (!forest.shine().equals(lying)) {
            forest.shine().filter(at -> level.getBlockState(at).is(Blocks.LIGHT)).ifPresent(at -> level.removeBlock(at, false));
            lying.ifPresent(at -> level.setBlockAndUpdate(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, Balance.get().town().shardLight())));
            forest.shine(lying);
        }
    }

    @SubscribeEvent
    static void drop(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.getSource().is(GONE)) {
            Vec3 at = edge(player.serverLevel(), player.blockPosition());
            event.getDrops().forEach(item -> {
                item.setDeltaMovement(Vec3.ZERO);
                item.setPos(at);
            });
        }
        if (event.getDrops().stream().anyMatch(Escape::shard)) {
            Forest.of(player.server).shardLies(true);
        }
    }

    @SubscribeEvent
    static void keep(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity item && !event.getLevel().isClientSide() && shard(item)) {
            item.setUnlimitedLifetime();
            item.setInvulnerable(true);
        }
    }

    @SubscribeEvent
    static void spawn(FinalizeSpawnEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            Forest forest = Forest.of(level.getServer());
            boolean lifeless = forest.site().filter(site -> site.lifeless(event.getEntity().blockPosition())).isPresent();
            boolean over = forest.shard() == Region.Shard.TAKEN && forest.seen().dark(event.getEntity().blockPosition());
            if (event.getSpawnType() == MobSpawnType.NATURAL && (lifeless || over)) {
                event.setSpawnCancelled(true);
            }
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        edge = Optional.empty();
        half = 0;
        rest = 0;
        still = true;
        warned.clear();
    }
}
