package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Ruin {
    private static final int CHECK_TICKS = 20;
    private static final int DEEP = 4;
    private static final int HIGH = 4;
    private static final int SEEN_BLOCKS = 7;
    private static final int TALL = 16;
    private static final int WIDE = 4;

    private Ruin() {}

    private static Frame frame(Trip.Station station) {
        return new Frame(station.at(), station.facing().getOpposite());
    }

    private static Block burnt(BlockPos at) {
        int mix = Works.mix(at, 7);
        return mix < 3 ? Blocks.DARK_OAK_PLANKS : mix < 5 ? Blocks.STRIPPED_DARK_OAK_WOOD : mix == 5 ? Blocks.COAL_BLOCK : Blocks.BLACK_CONCRETE_POWDER;
    }

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        BlockPos base = Land.ground(level, station.at().getX(), station.at().getZ());
        Frame frame = new Frame(base, station.facing().getOpposite());
        Works.clear(level, base.above(), WIDE + 3, TALL);
        for (int right = -WIDE - 2; right <= WIDE + 2; right++) {
            for (int out = -DEEP - 2; out <= DEEP + 2; out++) {
                BlockPos column = frame.at(right, 0, out);
                int beyond = Math.max(0, Math.max(Math.abs(right) - WIDE, Math.abs(out) - DEEP));
                BlockPos ground = Land.ground(level, column.getX(), column.getZ());
                int target = Mth.clamp(ground.getY(), base.getY() - beyond, base.getY() + beyond);
                for (int y = target + HIGH + 2; y > target; y--) {
                    Works.set(level, column.atY(y), Blocks.AIR);
                }
                for (int y = target; y > ground.getY(); y--) {
                    Works.set(level, column.atY(y), Blocks.DIRT);
                }
                int mix = Works.mix(column, 6);
                Works.set(level, column.atY(target), mix < 2 ? Blocks.COARSE_DIRT : mix == 2 ? Blocks.GRAVEL : beyond > 0 ? Blocks.GRASS_BLOCK : mix == 3 ? Blocks.TUFF : Blocks.SPRUCE_PLANKS);
            }
        }
        for (int right = -WIDE; right <= WIDE; right++) {
            for (int out = -DEEP; out <= DEEP; out++) {
                boolean wall = Math.abs(right) == WIDE || Math.abs(out) == DEEP;
                boolean corner = Math.abs(right) == WIDE && Math.abs(out) == DEEP;
                boolean back = out == -DEEP;
                boolean door = out == DEEP && right == 0;
                BlockPos at = frame.at(right, 0, out);
                int stands = !wall || door ? 0 : back ? HIGH - Math.max(0, Math.abs(right) - 2) : corner ? 2 + Works.mix(at, 3) : Works.mix(at, 3);
                for (int up = 1; up <= stands; up++) {
                    Works.set(level, at.above(up), corner ? Blocks.STRIPPED_DARK_OAK_LOG : up == 1 && !back ? Blocks.COBBLESTONE : back && Math.abs(right) < 2 ? Blocks.SPRUCE_PLANKS : burnt(at.above(up)));
                }
                if (!wall && Works.mix(at, 9) == 0) {
                    Works.set(level, at.above(), Blocks.BLACK_CARPET);
                }
            }
        }
        for (int each = 0; each < 5; each++) {
            Works.set(level, frame.at(-3 + each, 1 + each / 3, 1), Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, frame.right().getAxis()));
        }
        for (int up = 1; up <= HIGH + 2; up++) {
            for (int along = 0; along < 2; along++) {
                if (up <= HIGH + 2 - along * 3 && (along == 1 || up != 1)) {
                    Works.set(level, frame.at(3, up, -2 + along), Works.mix(frame.at(3, up, along), 3) == 0 ? Blocks.COBBLESTONE : Blocks.BRICKS);
                }
            }
        }
        Works.set(level, frame.at(3, 1, -2), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        Works.set(level, frame.at(3, 1, -3), Blocks.CAULDRON);
        Works.set(level, frame.at(-3, 1, -3), Blocks.HAY_BLOCK);
        Works.set(level, frame.at(-3, 1, -2), Blocks.GRAY_CARPET);
        Works.set(level, frame.at(2, 1, -1), Blocks.FERN);
        Works.set(level, frame.at(3, 1, 2), Blocks.SHORT_GRASS);
        for (int right = -WIDE; right <= WIDE; right++) {
            Works.foot(level, frame.at(right, 0, -DEEP), Blocks.COBBLESTONE.defaultBlockState());
        }
        hang(level, frame);
        chest(level, frame);
        return base;
    }

    private static void hang(ServerLevel level, Frame frame) {
        level.registryAccess().registryOrThrow(Registries.PAINTING_VARIANT).getHolder(Wayfarer.id("drawing")).ifPresent(drawing -> {
            Painting painting = new Painting(level, frame.at(0, 2, 1 - DEEP), frame.front(), drawing);
            if (!painting.survives()) {
                painting = new Painting(level, frame.at(0, 2, 1 - DEEP).relative(frame.right()), frame.front(), drawing);
            }
            level.addFreshEntity(painting);
        });
    }

    private static void chest(ServerLevel level, Frame frame) {
        BlockPos at = frame.at(-1, 1, 1 - DEEP);
        level.setBlockAndUpdate(at, Blocks.BARREL.defaultBlockState());
        if (level.getBlockEntity(at) instanceof BarrelBlockEntity barrel) {
            barrel.setItem(13, new ItemStack(Things.MUSIC_BOX.get()));
            barrel.setItem(11, new ItemStack(Items.PAPER, 2));
            barrel.setItem(15, new ItemStack(Items.CHARCOAL, 3));
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || trip.said("drawing")) {
            return;
        }
        ServerLevel level = server.overworld();
        trip.station(Trip.Kind.DRAWING).filter(Trip.Station::raised).map(Ruin::frame).map(frame -> Vec3.atCenterOf(frame.at(0, 2, 1 - DEEP))).ifPresent(drawing -> level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.position().closerThan(drawing, SEEN_BLOCKS)).stream().filter(player -> !Talks.hears(player) && looks(player, drawing)).findFirst().ifPresent(player -> {
            trip.say("drawing");
            Talk talk = Talk.everywhere(Voice.NARRATOR, server).say(Voice.NARRATOR, "drawing.wayfarer.shows").say(Voice.NARRATOR, "drawing.wayfarer.roared");
            if (trip.said(Company.FIRST)) {
                talk.say(Voice.WAYFARER, "voice.wayfarer.drawing");
            }
            Talks.start(talk);
        }));
    }

    private static boolean looks(ServerPlayer player, Vec3 at) {
        return player.getLookAngle().dot(at.subtract(player.getEyePosition()).normalize()) > 0.8;
    }
}
