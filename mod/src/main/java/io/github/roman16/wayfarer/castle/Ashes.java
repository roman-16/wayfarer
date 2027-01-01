package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.burned.Soot;
import io.github.roman16.wayfarer.castle.Castle.Fate;
import io.github.roman16.wayfarer.dragon.PassingDragon;
import io.github.roman16.wayfarer.dragon.Scorch;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Shift;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Ashes {
    private static final TicketType<ChunkPos> TICKET = TicketType.create("wayfarer_ashes", Comparator.comparingLong(ChunkPos::toLong), 40);
    private static final int ABOVE = 90;
    private static final int AT_ONCE = 4096;
    private static final int BURNS_TICKS = 1800;
    private static final int CHUNK = 16;
    private static final int COMES_FROM = 14500;
    private static final int COMES_UNTIL = 21000;
    private static final int FALLS_FROM = 360;
    private static final int FALLS_TICKS = 900;
    private static final int FLARES_TICKS = 110;
    private static final int FLIES = 560;
    private static final int OVER = 800;
    private static final int ROARS = 3;
    private static final int ROARS_TICKS = 12;
    private static final int ROAR_TICKS = 160;
    private static final int SEEN_BLOCKS = 256;
    private static final int SLICE = 8;
    private static final int SOOTY = 8;
    private static final int SPARKS = 10;
    private static final int SWEEPS_TICKS = 250;

    private static int burning = -1;
    private static Shift shift;
    private static int since = -1;

    private Ashes() {}

    static boolean comes(ServerLevel level) {
        return since >= 0 || Castle.of(level.getServer()).fate() == Fate.BURNED;
    }

    private static int along(Frame town, BlockPos at) {
        BlockPos off = at.subtract(town.origin());
        return off.getX() * town.front().getStepX() + off.getZ() * town.front().getStepZ();
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        Castle castle = Castle.of(server);
        if (castle.standing().isEmpty() || castle.fate() != Fate.LEAVING && castle.fate() != Fate.BURNED) {
            return;
        }
        Frame town = castle.standing().get();
        List<ServerPlayer> near = near(level, town);
        if (!near.isEmpty() && !castle.charred()) {
            ChunkPos middle = new ChunkPos(town.origin());
            level.getChunkSource().addRegionTicket(TICKET, middle, Hill.REACH / CHUNK + 2, middle);
        }
        boolean loaded = Land.loaded(level, town.origin(), Hill.REACH);
        if (castle.fate() == Fate.BURNED) {
            if (burning >= 0 && loaded) {
                burns(level, castle, town);
            } else if (!castle.charred() && loaded && chars(level, town, 1)) {
                castle.chars();
                glow(level, town, false);
            }
            return;
        }
        long day = level.getDayTime() / Level.TICKS_PER_DAY;
        long time = Rounds.time(level);
        if (since < 0) {
            if (day > castle.fateOn() + 1 || day > castle.fateOn() && time > COMES_UNTIL) {
                castle.fate(Fate.BURNED, level.getDayTime());
                Talks.narrate(server, "castle.wayfarer.far");
            } else if (day > castle.fateOn() && time >= COMES_FROM && loaded && !near.isEmpty()) {
                since = 0;
            }
            return;
        }
        Vec3 middle = Vec3.atCenterOf(town.origin());
        if (since % ROAR_TICKS == 0 && since < ROARS * ROAR_TICKS) {
            level.playSound(null, middle.x, middle.y + ABOVE, middle.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 16, 0.6f);
            Talks.narrate(near, "castle.wayfarer.roar." + (since / ROAR_TICKS + 1));
        }
        if (since == FLIES) {
            PassingDragon.raid(level, Vec3.atCenterOf(town.at(0, 0, Hill.WALL)), Vec3.atLowerCornerOf(town.back().getNormal()), Hill.WALL * 2, () -> lights(level, castle));
        }
        if (since == OVER) {
            lights(level, castle);
        }
        since++;
    }

    private static List<ServerPlayer> near(ServerLevel level, Frame town) {
        return level.getPlayers(player -> player.position().closerThan(Vec3.atCenterOf(town.origin()), SEEN_BLOCKS));
    }

    private static void lights(ServerLevel level, Castle castle) {
        if (burning < 0 && castle.fate() == Fate.LEAVING) {
            burning = 0;
            since = -1;
            castle.fate(Fate.BURNED, level.getDayTime());
        }
    }

    private static void burns(ServerLevel level, Castle castle, Frame town) {
        List<ServerPlayer> near = near(level, town);
        int front = Hill.WALL - burning * Hill.WALL * 2 / SWEEPS_TICKS;
        if (burning < SWEEPS_TICKS) {
            for (int each = 0; each < 8; each++) {
                BlockPos at = town.at(level.random.nextInt(Hill.WALL) - Hill.WALL / 2, 10 + level.random.nextInt(24), front + each);
                for (ServerPlayer player : near) {
                    level.sendParticles(player, ParticleTypes.FLAME, true, at.getX(), at.getY(), at.getZ(), 30, 5, 4, 2, 0.1);
                }
            }
            if (burning % 10 == 0) {
                level.playSound(null, town.at(0, 20, front), SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 9, 0.7f);
                glow(level, town, true);
            }
        }
        if (burning % ROARS_TICKS == 0) {
            level.playSound(null, town.at(level.random.nextInt(80) - 40, 20, level.random.nextInt(80) - 40), SoundEvents.FIRE_AMBIENT, SoundSource.HOSTILE, 10, 0.6f);
        }
        if (burning < BURNS_TICKS - FLARES_TICKS) {
            fires(level, town);
            sparks(level, town, near);
        }
        if (!castle.charred() && burning > FALLS_FROM && chars(level, town, Math.clamp((double) (burning - FALLS_FROM) / FALLS_TICKS, 0, 1))) {
            castle.chars();
        }
        if (++burning >= BURNS_TICKS && castle.charred()) {
            burning = -1;
            glow(level, town, false);
            after(level.getServer());
        }
    }

    private static int reached(Frame town, BlockPos at) {
        return burning - (Hill.WALL - along(town, at)) * SWEEPS_TICKS / (Hill.WALL * 2);
    }

    private static void fires(ServerLevel level, Frame town) {
        for (House house : House.all()) {
            Frame frame = house.frame(town);
            int lit = reached(town, frame.origin());
            if (lit >= 0 && lit % FLARES_TICKS == 0) {
                boolean fell = lit > FALLS_FROM;
                flares(level, frame.at(0, fell ? 6 : house.tall() + 2, 0));
            }
        }
        for (int[] spot : new int[][] {{0, 12}, {-Keep.TOWER, Keep.TOWER}, {Keep.TOWER, Keep.TOWER}, {0, 0}}) {
            BlockPos at = town.at(spot[0], Hill.PLAZA + 1, spot[1]);
            int lit = reached(town, at);
            if (lit >= 0 && lit % FLARES_TICKS == 0) {
                flares(level, spot[1] == 12 ? at : at.above(lit > FALLS_FROM ? 12 : 30));
            }
        }
    }

    private static void flares(ServerLevel level, BlockPos at) {
        Scorch scorch = new Scorch(Things.SCORCH.get(), level);
        scorch.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        level.addFreshEntity(scorch);
    }

    private static void sparks(ServerLevel level, Frame town, List<ServerPlayer> near) {
        List<House> houses = House.all();
        for (int each = 0; each < SPARKS; each++) {
            House house = houses.get(level.random.nextInt(houses.size()));
            BlockPos at = house.frame(town).at(level.random.nextInt(5) - 2, reached(town, house.frame(town).origin()) > FALLS_FROM ? 4 : house.tall(), level.random.nextInt(5) - 2);
            if (reached(town, at) < 0) {
                continue;
            }
            for (ServerPlayer player : near) {
                level.sendParticles(player, ParticleTypes.FLAME, true, at.getX(), at.getY(), at.getZ(), 12, 2.5, 2, 2.5, 0.06);
                level.sendParticles(player, ParticleTypes.LAVA, true, at.getX(), at.getY(), at.getZ(), 1, 2, 1, 2, 0);
                level.sendParticles(player, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, at.getX(), at.getY() + 3.0, at.getZ(), 0, 0, 0.12, 0, 1);
            }
        }
    }

    private static void glow(ServerLevel level, Frame town, boolean now) {
        for (House house : House.all()) {
            for (BlockPos at : List.of(house.frame(town).at(0, house.tall() + 4, 0), house.step(town).above(2))) {
                BlockState state = level.getBlockState(at);
                if (now ? state.isAir() && reached(town, at) >= 0 : state.is(Blocks.LIGHT)) {
                    level.setBlockAndUpdate(at, now ? Blocks.LIGHT.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    private static void after(MinecraftServer server) {
        Talk talk = Talk.everywhere(Voice.WAYFARER, server).say(Voice.DRAGON, "verdict.wayfarer.burned");
        Talks.start(talk.ask(new Answer("verdict.wayfarer.ask.everybody", () -> talk.say(Voice.DRAGON, "verdict.wayfarer.counted")), new Answer("verdict.wayfarer.ask.silence", () -> talk.say(Voice.DRAGON, "verdict.wayfarer.silence"))));
    }

    private static boolean chars(ServerLevel level, Frame town, double share) {
        if (shift == null) {
            Comparator<BlockPos> first = Comparator.comparingInt(at -> -along(town, at) / SLICE);
            shift = new Shift(level, sooty(level, town), first.thenComparing(Comparator.comparingInt((BlockPos at) -> at.getY()).reversed()));
        }
        boolean done = shift.lay(level, share, AT_ONCE);
        if (done) {
            shift = null;
        }
        return done;
    }

    private static double noise(BlockPos at, double scale) {
        double x = at.getX() * scale;
        double z = at.getZ() * scale;
        return (Math.sin(x + Math.sin(z * 0.7) * 1.3) + Math.sin(z * 1.1) + Math.sin((x - z) * 0.6 + 2)) / 6 + 0.5;
    }

    private static int stands(Frame town, BlockPos at, int right, int out) {
        boolean keep = Math.abs(right) <= Keep.TOWER + 4 && Math.abs(out) <= Keep.TOWER + 4;
        double ragged = noise(at, 0.55) + Works.mix(at.atY(0), 5) * 0.05;
        return Hill.height(right, out) + (int) Math.round(keep ? 9 + 22 * ragged : 2 + 7 * ragged);
    }

    static Sketch sooty(ServerLevel level, Frame town) {
        Sketch sooty = new Sketch();
        Raisers.town(town).blocks().forEach((at, planned) -> {
            BlockState now = level.getBlockState(at);
            if (planned.isAir() || !now.is(planned.getBlock())) {
                return;
            }
            BlockPos off = at.subtract(town.origin());
            int right = off.getX() * town.right().getStepX() + off.getZ() * town.right().getStepZ();
            int out = along(town, at);
            remains(level, at, now, off.getY() > stands(town, at, right, out)).ifPresent(state -> sooty.set(at, state));
        });
        for (House house : House.all()) {
            for (BlockPos at : house.shutters(town)) {
                if (level.getBlockState(at).is(Blocks.SPRUCE_TRAPDOOR)) {
                    sooty.set(at, Blocks.AIR);
                }
            }
        }
        return sooty;
    }

    private static Optional<BlockState> remains(ServerLevel level, BlockPos at, BlockState now, boolean fell) {
        int mix = Works.mix(at, 16);
        boolean full = now.isCollisionShapeFullBlock(level, at);
        if (fell) {
            return Optional.of(Blocks.AIR.defaultBlockState());
        }
        if (now.is(BlockTags.LOGS)) {
            return Optional.of(mix < 6 ? Blocks.AIR.defaultBlockState() : (mix < 8 ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.DARK_OAK_LOG).withPropertiesOf(now));
        }
        if (now.is(BlockTags.MINEABLE_WITH_PICKAXE) && full) {
            return Optional.of(Soot.stone(at, SOOTY).defaultBlockState());
        }
        if (now.is(BlockTags.MINEABLE_WITH_PICKAXE) && (now.is(BlockTags.WALLS) || now.is(BlockTags.STAIRS) || now.is(BlockTags.SLABS))) {
            return Optional.empty();
        }
        if (now.is(BlockTags.DIRT)) {
            return Optional.of(Blocks.COARSE_DIRT.defaultBlockState());
        }
        if (full && now.is(BlockTags.PLANKS)) {
            return Optional.of(mix < 6 ? Blocks.COARSE_DIRT.defaultBlockState() : mix < 12 ? Blocks.AIR.defaultBlockState() : Blocks.DARK_OAK_PLANKS.defaultBlockState());
        }
        return Optional.of(mix == 0 ? Blocks.BLACK_CARPET.defaultBlockState() : Blocks.AIR.defaultBlockState());
    }

    static void forget() {
        burning = -1;
        shift = null;
        since = -1;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
