package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Campfires;
import io.github.roman16.wayfarer.trip.Land;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Belly {
    private static final TicketType<ChunkPos> TICKET = TicketType.create("wayfarer_worm", Comparator.comparingLong(ChunkPos::toLong), 200);
    private static final double COUGHED_UP = 0.9;
    private static final int CHECK_TICKS = 10;
    private static final int DARK_TICKS = 12;
    private static final int EMPTY_TICKS = 200;
    private static final int HELD_CHUNKS = 2;
    private static final int LOADED_BLOCKS = 16;
    private static final int OUT_ASIDE = 7;
    private static final int WIDE = 24;

    private static final Map<UUID, Integer> goingIn = new HashMap<>();
    private static final Map<UUID, Exit> goingOut = new HashMap<>();
    private static int emptied;
    private static List<BlockPos> tide;
    private static boolean high = true;

    private Belly() {}

    private record Exit(BlockPos at, int from) {}

    public record Dark(int ticks) implements CustomPacketPayload {
        public static final Type<Dark> TYPE = new Type<>(Wayfarer.id("dark"));
        public static final StreamCodec<ByteBuf, Dark> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Dark::ticks, Dark::new);

        @Override
        public Type<Dark> type() {
            return TYPE;
        }
    }

    static Optional<ServerLevel> level(MinecraftServer server) {
        return Optional.ofNullable(server.getLevel(Inside.LEVEL));
    }

    static boolean inside(Entity entity) {
        return entity.level().dimension() == Inside.LEVEL;
    }

    private static void hold(ServerLevel level, BlockPos at) {
        ChunkPos chunk = new ChunkPos(at);
        level.getChunkSource().addRegionTicket(TICKET, chunk, HELD_CHUNKS, chunk);
    }

    static void swallow(ServerLevel level, List<ServerPlayer> players) {
        level(level.getServer()).ifPresent(inside -> hold(inside, Inside.arrival()));
        for (ServerPlayer player : players) {
            if (goingIn.putIfAbsent(player.getUUID(), level.getServer().getTickCount() + DARK_TICKS) == null) {
                player.stopRiding();
                PacketDistributor.sendToPlayer(player, new Dark(DARK_TICKS));
                level.playSound(null, player.blockPosition(), Things.WORM_SWALLOWS.get(), SoundSource.HOSTILE, 2, 1);
            }
        }
    }

    static void spitOut(ServerPlayer player) {
        if (goingOut.putIfAbsent(player.getUUID(), new Exit(outside(player.server), player.server.getTickCount() + DARK_TICKS)) == null) {
            PacketDistributor.sendToPlayer(player, new Dark(DARK_TICKS));
        }
    }

    static BlockPos outside(MinecraftServer server) {
        Desert desert = Desert.of(server);
        return desert.bed().map(bed -> bed.at().relative(Direction.fromYRot(bed.yaw()), OUT_ASIDE)).orElseGet(() -> desert.beam().orElse(server.overworld().getSharedSpawnPos()));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        swallowed(server).forEach(Belly::enter);
        coughed(server);
        level(server).ifPresent(inside -> {
            empty(server, inside);
            List<ServerPlayer> guests = inside.players();
            if (guests.isEmpty()) {
                return;
            }
            Father.attend(inside);
            swell(inside);
            if (server.getTickCount() % CHECK_TICKS == 0) {
                hold(server.overworld(), outside(server));
                for (ServerPlayer guest : List.copyOf(guests)) {
                    watch(server, guest);
                }
            }
        });
    }

    private static List<ServerPlayer> swallowed(MinecraftServer server) {
        List<ServerPlayer> swallowed = new ArrayList<>();
        goingIn.entrySet().removeIf(entry -> {
            if (entry.getValue() > server.getTickCount()) {
                return false;
            }
            Optional.ofNullable(server.getPlayerList().getPlayer(entry.getKey())).filter(ServerPlayer::isAlive).ifPresent(swallowed::add);
            return true;
        });
        return swallowed;
    }

    private static void coughed(MinecraftServer server) {
        ServerLevel level = server.overworld();
        for (Map.Entry<UUID, Exit> going : List.copyOf(goingOut.entrySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(going.getKey());
            Exit exit = going.getValue();
            if (player == null || !player.isAlive() || !inside(player)) {
                goingOut.remove(going.getKey());
                continue;
            }
            hold(level, exit.at());
            if (exit.from() <= server.getTickCount() && Land.loaded(level, exit.at(), LOADED_BLOCKS)) {
                goingOut.remove(going.getKey());
                leave(player, exit.at());
            }
        }
    }

    private static void enter(ServerPlayer player) {
        level(player.server).ifPresent(inside -> {
            Vec3 at = Vec3.atBottomCenterOf(Inside.arrival()).add(0, 0, player.getRandom().nextDouble() - 0.5);
            player.changeDimension(new DimensionTransition(inside, at, Vec3.ZERO, Direction.EAST.toYRot(), 0, DimensionTransition.DO_NOTHING));
            Talks.narrate(List.of(player), "worm.wayfarer.inside");
        });
    }

    private static void leave(ServerPlayer player, BlockPos near) {
        ServerLevel level = player.server.overworld();
        BlockPos ground = Land.ground(level, near.getX() + player.getRandom().nextInt(3) - 1, near.getZ() + player.getRandom().nextInt(3) - 1).above();
        Vec3 at = Campfires.beside(level, ground).orElse(Vec3.atBottomCenterOf(ground));
        float yaw = Desert.of(player.server).bed().map(bed -> bed.yaw() + 180).orElse(player.getYRot());
        player.changeDimension(new DimensionTransition(level, at.add(0, 0.5, 0), new Vec3(0, COUGHED_UP, 0), yaw, 0, DimensionTransition.DO_NOTHING));
        player.resetFallDistance();
        Worm.softly(player);
        Worm.coughs(player.server);
        level.playSound(null, ground, Things.WORM_COUGHS.get(), SoundSource.HOSTILE, 3, 1);
    }

    private static void watch(MinecraftServer server, ServerPlayer guest) {
        Desert desert = Desert.of(server);
        if (desert.bed().isPresent()) {
            spitOut(guest);
            return;
        }
        double x = guest.getX();
        boolean lost = guest.getY() < Inside.middleY(Mth.clamp(x, 0, Inside.LONG)) - WIDE || x < -2 || x > Inside.LONG + 2;
        if (lost || x < Inside.MOUTH_TO && Breath.phase(guest.level().getGameTime(), x) == Breath.Phase.OUT) {
            spitOut(guest);
        }
        if (!desert.shardSeen() && guest.blockPosition().closerThan(Inside.shard(), Wound.SEEN_BLOCKS)) {
            desert.seeShard();
        }
    }

    private static void swell(ServerLevel inside) {
        boolean wanted = Breath.phase(inside.getGameTime(), Inside.LAKE_FROM + 1) != Breath.Phase.IN;
        if (wanted == high) {
            return;
        }
        high = wanted;
        if (tide == null) {
            tide = BlockPos.betweenClosedStream(Inside.LAKE_FROM, Inside.water() + 1, -WIDE, Inside.LAKE_TO, Inside.water() + 1, WIDE).filter(at -> Inside.hollow(at.getX(), at.getY(), at.getZ()))
                    .map(BlockPos::immutable).toList();
        }
        for (BlockPos at : tide) {
            BlockState now = inside.getBlockState(at);
            if (high ? now.isAir() : now.is(Blocks.WATER)) {
                inside.setBlock(at, (high ? Blocks.WATER : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    private static void empty(MinecraftServer server, ServerLevel inside) {
        Desert desert = Desert.of(server);
        if (desert.emptied() || desert.bed().isEmpty() || !server.overworld().isLoaded(outside(server))) {
            return;
        }
        for (int x = 0; x <= Inside.LONG; x += HELD_CHUNKS * 16) {
            hold(inside, new BlockPos(x, 0, 0));
        }
        if (++emptied % CHECK_TICKS != 0) {
            return;
        }
        ServerLevel level = server.overworld();
        BlockPos out = Land.ground(level, outside(server).getX(), outside(server).getZ()).above();
        List<ItemEntity> lying = new ArrayList<>();
        inside.getEntities().getAll().forEach(entity -> {
            if (entity instanceof ItemEntity item && item.isAlive()) {
                lying.add(item);
            }
        });
        lying.forEach(item -> {
            bring(level, out, item.getItem().copy());
            item.discard();
        });
        if (emptied >= EMPTY_TICKS) {
            for (int x = -1; x <= Inside.LONG / 16; x++) {
                for (int z = -2; z <= 1; z++) {
                    List.copyOf(inside.getChunk(x, z).getBlockEntities().values()).forEach(holder -> unpack(level, out, holder));
                }
            }
            desert.empty();
        }
    }

    private static void unpack(ServerLevel level, BlockPos out, BlockEntity holder) {
        if (holder instanceof RandomizableContainer loot && loot.getLootTable() != null) {
            return;
        }
        IItemHandler items = holder.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, holder.getBlockPos(), null);
        for (int slot = 0; items != null && slot < items.getSlots(); slot++) {
            ItemStack held = items.extractItem(slot, Integer.MAX_VALUE, false);
            if (!held.isEmpty()) {
                bring(level, out, held);
            }
        }
    }

    private static void bring(ServerLevel level, BlockPos out, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, out.getX() + 0.5, out.getY() + 0.5, out.getZ() + 0.5, stack);
        item.setUnlimitedLifetime();
        level.addFreshEntity(item);
    }

    @SubscribeEvent
    static void escape(EntityTeleportEvent event) {
        boolean pearl = event instanceof EntityTeleportEvent.EnderPearl;
        if ((pearl || event instanceof EntityTeleportEvent.ChorusFruit) && inside(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void keeps(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getLevel().dimension() == Inside.LEVEL && event.getEntity() instanceof ItemEntity item) {
            item.setUnlimitedLifetime();
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        emptied = 0;
        goingIn.clear();
        goingOut.clear();
        high = true;
        tide = null;
    }
}
