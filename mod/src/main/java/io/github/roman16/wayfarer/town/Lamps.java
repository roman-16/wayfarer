package io.github.roman16.wayfarer.town;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Region;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Lamps {
    private static final int EVERY_TICKS = 20;
    private static final int NONE = -1;
    private static final Queue<BlockPos> fresh = new ConcurrentLinkedQueue<>();
    private static final Set<BlockPos> loaded = ConcurrentHashMap.newKeySet();
    private static int out = NONE;

    private Lamps() {}

    static int wanted(Level level, BlockPos at) {
        if (level.dimension() != Level.OVERWORLD) {
            return 0;
        }
        Forest.Seen seen = level.getServer() == null ? Forest.known() : Forest.of(level.getServer()).seen();
        return seen.shard() == Region.Shard.TAKEN ? 0 : seen.site().map(site -> Town.hung(site, at)).orElse(0);
    }

    static void hung(Level level, BlockPos at) {
        if (level instanceof ServerLevel && level.dimension() == Level.OVERWORLD) {
            loaded.add(at.immutable());
        }
    }

    static void gone(Level level, BlockPos at) {
        if (level instanceof ServerLevel && level.dimension() == Level.OVERWORLD) {
            loaded.remove(at);
        }
    }

    public static void goOut() {
        out = 0;
    }

    static boolean goingOut() {
        return out != NONE;
    }

    private static void light(ServerLevel level, BlockPos at, int light) {
        BlockState state = level.getBlockState(at);
        if (state.is(Things.DIGGERS_LAMP.get()) && state.getValue(DiggersLampBlock.LIGHT) != light) {
            level.setBlockAndUpdate(at, state.setValue(DiggersLampBlock.LIGHT, light));
        }
    }

    private static int least(ServerLevel level, Optional<Town.Site> site) {
        return site.map(town -> town.box().minY()).orElse(level.getMinBuildHeight());
    }

    private static void sweep(ServerLevel level, Forest forest) {
        int ticks = Balance.get().town().lampsOutTicks();
        int least = least(level, forest.site());
        int most = forest.head().map(BlockPos::getY).orElse(level.getMaxBuildHeight());
        int before = Mth.lerpInt((float) out / ticks, least, most);
        out++;
        int line = out >= ticks ? level.getMaxBuildHeight() : Mth.lerpInt((float) out / ticks, least, most);
        boolean heard = false;
        for (BlockPos at : loaded) {
            if (at.getY() < line) {
                heard |= at.getY() >= before;
                light(level, at, 0);
            }
        }
        if (heard && out % 4 == 0) {
            forest.site().ifPresent(town -> level.playSound(null, town.middle().atY(line), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 3, 0.5f));
        }
        if (out >= ticks) {
            out = NONE;
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        Forest forest = Forest.of(server);
        for (BlockPos at = fresh.poll(); at != null; at = fresh.poll()) {
            if (level.isLoaded(at) && !goingOut()) {
                light(level, at, wanted(level, at));
            }
        }
        if (goingOut()) {
            sweep(level, forest);
        }
        if (server.getTickCount() % EVERY_TICKS == 0) {
            forest.home().map(Forest.Home::lamp).filter(level::isLoaded).ifPresent(at -> evening(level, forest, at));
        }
    }

    public static boolean evening(Level level) {
        Balance.Town balance = Balance.get().town();
        long time = Math.floorMod(level.getDayTime(), (long) Level.TICKS_PER_DAY);
        return time >= balance.herLampTicks() && time < Balance.get().beam().dawnTicks();
    }

    private static void evening(ServerLevel level, Forest forest, BlockPos hers) {
        if (forest.shard() == Region.Shard.TAKEN) {
            return;
        }
        if (evening(level) && level.isEmptyBlock(hers)) {
            level.setBlockAndUpdate(hers, Things.DIGGERS_LAMP.get().defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        light(level, hers, evening(level) ? wanted(level, hers) : 0);
    }

    @SubscribeEvent
    static void load(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || !(event.getChunk() instanceof LevelChunk chunk)) {
            return;
        }
        LevelChunkSection[] sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            if (!sections[index].hasOnlyAir() && sections[index].maybeHas(state -> state.is(Things.DIGGERS_LAMP.get()))) {
                note(chunk, sections[index], SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index)));
            }
        }
    }

    private static void note(LevelChunk chunk, LevelChunkSection section, int bottom) {
        for (int index = 0; index < LevelChunkSection.SECTION_SIZE; index++) {
            int x = index & 15;
            int y = index >> 8;
            int z = index >> 4 & 15;
            if (section.getBlockState(x, y, z).is(Things.DIGGERS_LAMP.get())) {
                BlockPos at = chunk.getPos().getBlockAt(x, bottom + y, z);
                loaded.add(at);
                fresh.add(at);
            }
        }
    }

    @SubscribeEvent
    static void unload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            ChunkPos chunk = event.getChunk().getPos();
            loaded.removeIf(at -> new ChunkPos(at).equals(chunk));
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        fresh.clear();
        loaded.clear();
        out = NONE;
    }
}
