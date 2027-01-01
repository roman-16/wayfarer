package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.walk.Sister;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class TollGate {
    public static final String BEATEN = "sisters.beaten";
    public static final String MET = "sisters.met";
    private static final int CLOSED = 4;
    private static final int DEEP = 3;
    private static final int FALLS_TICKS = 2;
    private static final int HIGH = 8;
    private static final int LIFTS_TICKS = 16;
    private static final int PASSAGE = 1;
    private static final int STAKES = 17;
    private static final int TICKS_A_SECOND = 20;
    private static final int TOP = 5;
    private static final int WIDE = 6;

    private static int downUntil;
    private static int falls = -1;
    private static int lifts = -1;

    private TollGate() {}

    static Frame frame(Trip.Station station) {
        return new Frame(station.at(), station.facing().getOpposite());
    }

    private static Optional<Frame> standing(MinecraftServer server) {
        return Trip.of(server).station(Trip.Kind.SISTERS).filter(Trip.Station::raised).map(TollGate::frame);
    }

    static BlockPos rope(Frame gate, int side) {
        return gate.at(PASSAGE + 1, 1, side * 2);
    }

    private static Block stone(BlockPos at) {
        return switch (Works.mix(at, 8)) {
            case 0 -> Blocks.CRACKED_STONE_BRICKS;
            case 1 -> Blocks.MOSSY_STONE_BRICKS;
            case 2 -> Blocks.COBBLESTONE;
            case 3 -> Blocks.ANDESITE;
            default -> Blocks.STONE_BRICKS;
        };
    }

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        BlockPos base = Land.ground(level, station.at().getX(), station.at().getZ());
        Frame gate = new Frame(base, station.facing().getOpposite());
        Works.clear(level, base.above(), WIDE + 6, HIGH * 3);
        ground(level, gate);
        house(level, gate);
        passage(level, gate);
        stakes(level, gate);
        camp(level, gate);
        int players = level.getServer().getPlayerCount();
        Sister shield = Works.spawn(level, Things.SISTER.get(), Vec3.atBottomCenterOf(spot(level, gate, -2)), gate.front().toYRot(), sister -> sister.stands(Sister.Role.SHIELD, spot(level, gate, -2), gate.front(), players));
        Works.spawn(level, Things.SISTER.get(), Vec3.atBottomCenterOf(spot(level, gate, 2)), gate.front().toYRot(), sister -> {
            sister.stands(Sister.Role.BLADES, spot(level, gate, 2), gate.front(), players);
            sister.pairs(shield);
        });
        return base;
    }

    static BlockPos spot(ServerLevel level, Frame gate, int right) {
        BlockPos at = gate.at(right, 0, DEEP + 3);
        return Land.ground(level, at.getX(), at.getZ()).above();
    }

    private static void ground(ServerLevel level, Frame gate) {
        for (int right = -WIDE - 4; right <= WIDE + 4; right++) {
            for (int out = -DEEP - 8; out <= DEEP + 8; out++) {
                int beyond = Math.max(0, Math.max(Math.abs(right) - WIDE - 1, Math.abs(out) - DEEP - 4));
                BlockPos column = gate.at(right, 0, out);
                BlockPos ground = Land.ground(level, column.getX(), column.getZ());
                int target = Math.clamp(ground.getY(), gate.origin().getY() - beyond, gate.origin().getY() + beyond);
                for (int y = Math.max(target, ground.getY()) + 4; y > target; y--) {
                    Works.set(level, column.atY(y), Blocks.AIR);
                }
                for (int y = ground.getY(); y < target; y++) {
                    Works.set(level, column.atY(y), Blocks.DIRT);
                }
                boolean road = Math.abs(right) <= 1 + Works.mix(column, 2);
                int mix = Works.mix(column, 6);
                Works.set(level, column.atY(target), road ? mix == 0 ? Blocks.GRAVEL : mix == 1 ? Blocks.COBBLESTONE : Blocks.DIRT_PATH : mix == 0 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK);
            }
        }
    }

    private static void house(ServerLevel level, Frame gate) {
        for (int right = -WIDE; right <= WIDE; right++) {
            for (int out = -DEEP; out <= DEEP; out++) {
                boolean passage = Math.abs(right) <= PASSAGE;
                boolean wall = Math.abs(right) == WIDE || Math.abs(out) == DEEP || Math.abs(right) == PASSAGE + 1;
                Works.foot(level, gate.at(right, 0, out), Blocks.COBBLESTONE.defaultBlockState());
                for (int up = 0; up <= HIGH; up++) {
                    BlockPos at = gate.at(right, up, out);
                    if (passage) {
                        if (up > TOP - Math.abs(right)) {
                            Works.set(level, at, stone(at));
                        } else if (up > 0) {
                            Works.set(level, at, Blocks.AIR);
                        }
                        continue;
                    }
                    boolean slit = wall && Math.abs(out) == DEEP && Math.abs(right) == 4 && (up == 2 || up == 3);
                    Works.set(level, at, up == 0 || up == TOP + 1 ? up == 0 ? Blocks.SPRUCE_PLANKS : stone(at) : slit ? Blocks.AIR : wall ? stone(at) : up == HIGH ? Blocks.SPRUCE_PLANKS : Blocks.AIR);
                }
                boolean edge = Math.abs(right) == WIDE || Math.abs(out) == DEEP;
                if (edge && (right + out) % 2 == 0) {
                    Works.set(level, gate.at(right, HIGH + 1, out), stone(gate.at(right, HIGH + 1, out)));
                }
            }
        }
        for (int flank : new int[] {-1, 1}) {
            BlockPos door = gate.at(flank * WIDE, 1, 0);
            Works.set(level, door, Blocks.AIR);
            Works.set(level, door.above(), Blocks.AIR);
            Sketch sketch = new Sketch();
            sketch.door(door, flank < 0 ? gate.left() : gate.right(), Blocks.SPRUCE_DOOR);
            BlockPos inner = gate.at(flank * (PASSAGE + 1), 1, 0);
            sketch.door(inner, flank < 0 ? gate.right() : gate.left(), Blocks.SPRUCE_DOOR);
            sketch.raise(level, Integer.MAX_VALUE);
            Works.set(level, gate.at(flank * 4, 4, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            Works.set(level, gate.at(flank * 4, 1, -2), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            Works.set(level, gate.at(flank * 5, 1, -2), Blocks.HAY_BLOCK);
            Works.set(level, gate.at(flank * 5, 1, 2), flank < 0 ? Blocks.GRINDSTONE : Blocks.BOOKSHELF);
        }
    }

    private static void passage(ServerLevel level, Frame gate) {
        for (int side : new int[] {-1, 1}) {
            strings(level, gate, side);
        }
        bars(level, gate, CLOSED);
        for (int out : new int[] {-DEEP - 1, DEEP + 1}) {
            for (int flank : new int[] {-1, 1}) {
                BlockPos lamp = gate.at(flank * (PASSAGE + 2), 4, out);
                Works.join(level, lamp, Blocks.SPRUCE_FENCE.defaultBlockState());
                Works.set(level, lamp.below(), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }
        Cottages.sign(level, gate.at(PASSAGE + 1, 2, DEEP + 1), gate.front(), DyeColor.BLACK, Map.of(1, Component.translatable("sign.wayfarer.toll"), 2, Component.translatable("sign.wayfarer.toll.more")));
    }

    private static void strings(ServerLevel level, Frame gate, int side) {
        for (int up = 0; up < CLOSED; up++) {
            Works.set(level, rope(gate, side).above(up), Things.TAUT_ROPE.get());
        }
    }

    private static void bars(ServerLevel level, Frame gate, int lifted) {
        for (int right = -PASSAGE; right <= PASSAGE; right++) {
            for (int up = 1; up <= TOP - Math.abs(right); up++) {
                BlockPos at = gate.at(right, up, 0);
                boolean shut = up > lifted;
                if (shut != level.getBlockState(at).is(Blocks.IRON_BARS)) {
                    if (shut) {
                        aside(level, gate, at);
                    }
                    level.setBlockAndUpdate(at, shut ? Blocks.IRON_BARS.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }
        for (int right = -PASSAGE; right <= PASSAGE; right++) {
            for (int up = 1; up <= TOP; up++) {
                BlockPos at = gate.at(right, up, 0);
                if (level.getBlockState(at).is(Blocks.IRON_BARS)) {
                    Works.join(level, at, Blocks.IRON_BARS.defaultBlockState());
                }
            }
        }
    }

    private static void aside(ServerLevel level, Frame gate, BlockPos at) {
        for (LivingEntity stands : level.getEntitiesOfClass(LivingEntity.class, new AABB(at).inflate(0.1))) {
            Vec3 off = stands.position().subtract(Vec3.atCenterOf(gate.origin()));
            Direction way = off.dot(Vec3.atLowerCornerOf(gate.front().getNormal())) >= 0 ? gate.front() : gate.back();
            Vec3 to = Vec3.atBottomCenterOf(gate.at(0, 1, 0).relative(way, 1)).add(Vec3.atLowerCornerOf(way.getNormal()).scale(0.3));
            stands.teleportTo(way.getAxis() == Direction.Axis.X ? to.x : stands.getX(), stands.getY(), way.getAxis() == Direction.Axis.Z ? to.z : stands.getZ());
        }
    }

    static void cuts(ServerLevel level, BlockPos at) {
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        standing(level.getServer()).filter(gate -> falls < 0 && lifts < 0 && downUntil == 0 && List.of(-1, 1).stream().anyMatch(side -> rope(gate, side).atY(0).equals(at.atY(0)))).ifPresent(gate -> {
            for (int side : new int[] {-1, 1}) {
                for (int up = 0; up < CLOSED; up++) {
                    Works.set(level, rope(gate, side).above(up), Blocks.AIR);
                }
            }
            level.playSound(null, at, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 2, 0.6f);
            level.playSound(null, at, SoundEvents.CHAIN_FALL, SoundSource.BLOCKS, 2, 0.6f);
            falls = 0;
        });
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        Optional<Frame> standing = standing(server).filter(gate -> level.isPositionEntityTicking(gate.origin()));
        if (standing.isEmpty()) {
            return;
        }
        Frame gate = standing.get();
        if (falls >= 0) {
            if (falls % FALLS_TICKS == 0) {
                int lifted = CLOSED - falls / FALLS_TICKS - 1;
                bars(level, gate, Math.max(0, lifted));
                if (lifted <= 0) {
                    falls = -1;
                    downUntil = server.getTickCount() + Balance.get().sisters().gateSeconds() * TICKS_A_SECOND;
                    lands(level, gate);
                    return;
                }
            }
            falls++;
        } else if (lifts >= 0) {
            if (lifts % LIFTS_TICKS == 0) {
                int lifted = lifts / LIFTS_TICKS + 1;
                bars(level, gate, Math.min(CLOSED, lifted));
                level.playSound(null, gate.at(0, 3, 0), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.5f, 0.6f);
                if (lifted >= CLOSED) {
                    lifts = -1;
                    for (int side : new int[] {-1, 1}) {
                        strings(level, gate, side);
                    }
                    return;
                }
            }
            lifts++;
        } else if (downUntil > 0 && server.getTickCount() >= downUntil || downUntil == 0 && server.getTickCount() % TICKS_A_SECOND == 0 && !level.getBlockState(rope(gate, 1)).is(Things.TAUT_ROPE.get())) {
            downUntil = 0;
            lifts = 0;
        }
    }

    private static void lands(ServerLevel level, Frame gate) {
        BlockPos at = gate.at(0, 1, 0);
        level.playSound(null, at, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 2, 0.5f);
        level.playSound(null, at, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2, 0.5f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT_PATH.defaultBlockState()), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 32, 1.2, 0.1, 0.4, 0.1);
    }

    static boolean shut(ServerLevel level, Trip.Station station) {
        return level.getBlockState(frame(station).at(0, 1, 0)).is(Blocks.IRON_BARS);
    }

    private static void stakes(ServerLevel level, Frame gate) {
        for (int right = WIDE + 1; right <= STAKES; right++) {
            for (int flank : new int[] {-1, 1}) {
                BlockPos column = gate.at(flank * right, 0, right / 7);
                BlockPos ground = Land.ground(level, column.getX(), column.getZ());
                int stands = 3 + Works.mix(column, 2) - (right > STAKES - 3 ? right - STAKES + 3 : 0);
                for (int up = 1; up <= stands; up++) {
                    Works.set(level, ground.above(up), up == stands ? Blocks.SPRUCE_FENCE : Blocks.SPRUCE_LOG);
                }
            }
        }
    }

    private static void camp(ServerLevel level, Frame gate) {
        BlockPos fire = gate.at(-5, 0, DEEP + 5);
        BlockPos on = Land.ground(level, fire.getX(), fire.getZ()).above();
        Works.set(level, on, Blocks.CAMPFIRE);
        Works.set(level, on.relative(gate.left(), 2), Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, gate.front().getAxis()));
        BlockPos table = gate.at(5, 0, DEEP + 4);
        BlockPos stands = Land.ground(level, table.getX(), table.getZ()).above();
        Works.set(level, stands, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        Works.set(level, stands.above(), Blocks.RED_CARPET);
        Works.set(level, stands.relative(gate.right()), Sketch.stairs(Blocks.SPRUCE_STAIRS, gate.right()));
    }

    public static void greet(Sister sister, ServerPlayer player) {
        Trip trip = Trip.of(player.server);
        if (Talks.about(sister) || sister.fights()) {
            return;
        }
        Talk talk = Talk.with(sister);
        if (trip.said(BEATEN)) {
            boolean shield = sister.role() == Sister.Role.SHIELD;
            talk.say(shield ? Voice.ELDER_SISTER : Voice.YOUNGER_SISTER, shield ? "sisters.wayfarer.after.elder" : "sisters.wayfarer.after.younger");
            Talks.start(talk);
            return;
        }
        boolean first = !trip.said(MET);
        trip.say(MET);
        talk.say(Voice.ELDER_SISTER, first ? "sisters.wayfarer.toll" : "sisters.wayfarer.again");
        if (first) {
            talk.say(Voice.YOUNGER_SISTER, "sisters.wayfarer.both");
        }
        Talks.start(asks(trip, talk, sister, player));
    }

    private static Talk asks(Trip trip, Talk talk, Sister sister, ServerPlayer player) {
        List<Answer> answers = new ArrayList<>();
        answers.add(new Answer("sisters.wayfarer.ask.fight", () -> talk.say(Voice.YOUNGER_SISTER, "sisters.wayfarer.fight").then(() -> sister.challenged(player))));
        if (!trip.said("sisters.asked.what")) {
            answers.add(new Answer("sisters.wayfarer.ask.what", () -> {
                trip.say("sisters.asked.what");
                asks(trip, talk.say(Voice.ELDER_SISTER, "sisters.wayfarer.what").say(Voice.YOUNGER_SISTER, "sisters.wayfarer.what.more"), sister, player);
            }));
        }
        answers.add(new Answer("sisters.wayfarer.ask.round", () -> talk.say(Voice.ELDER_SISTER, "sisters.wayfarer.round").say(Voice.YOUNGER_SISTER, "sisters.wayfarer.round.more")));
        return talk.ask(answers.toArray(Answer[]::new));
    }

    public static void forget() {
        downUntil = 0;
        falls = -1;
        lifts = -1;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
