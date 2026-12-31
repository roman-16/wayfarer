package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Agreement {
    private static final double SEEN_BLOCKS = 4.5;
    private static final int CHECK_TICKS = 10;
    private static final int CLEARED = 6;
    private static final int HIGH = 5;
    private static final int SEAL_SLOT = 13;

    private Agreement() {}

    static Frame frame(Trip.Station station) {
        return new Frame(station.at(), station.facing().getOpposite());
    }

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        BlockPos base = Land.ground(level, station.at().getX(), station.at().getZ());
        Frame frame = new Frame(base, station.facing().getOpposite());
        Works.clear(level, base.above(), CLEARED, HIGH * 3);
        Works.trample(level, base, 3);
        for (int right = -1; right <= 1; right++) {
            int high = HIGH - (right == 1 ? 1 : 0) - (right == -1 ? 0 : right == 0 ? -1 : 0);
            for (int up = 1; up <= high; up++) {
                BlockPos at = frame.at(right, up, 0);
                boolean scratched = right == 0 && up >= 2 && up <= 5;
                Works.set(level, at, scratched ? Things.SCRATCHED_STONE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, frame.front()) : (Works.mix(at, 3) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE).defaultBlockState());
                Works.set(level, frame.at(right, up, -1), Works.mix(at.above(), 3) == 0 ? Blocks.TUFF : Blocks.STONE);
            }
            Works.foot(level, frame.at(right, 1, 0), Blocks.STONE.defaultBlockState());
            Works.foot(level, frame.at(right, 1, -1), Blocks.STONE.defaultBlockState());
        }
        for (int[] stone : new int[][] {{-3, 1}, {3, -1}, {2, 2}, {-2, -3}}) {
            BlockPos at = frame.at(stone[0], 0, stone[1]);
            Works.set(level, Land.ground(level, at.getX(), at.getZ()).above(), Works.mix(at, 2) == 0 ? Blocks.MOSSY_COBBLESTONE_SLAB : Blocks.COBBLESTONE_SLAB);
        }
        BlockPos beside = frame.at(-2, 0, 1);
        BlockPos box = Land.ground(level, beside.getX(), beside.getZ()).above();
        level.setBlockAndUpdate(box, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        if (level.getBlockEntity(box) instanceof BarrelBlockEntity barrel) {
            barrel.setItem(SEAL_SLOT, new ItemStack(Things.SEAL.get()));
            barrel.setItem(SEAL_SLOT - 2, new ItemStack(Items.PAPER));
            barrel.setItem(SEAL_SLOT + 2, new ItemStack(Items.FEATHER));
        }
        return base;
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || trip.said("agreement")) {
            return;
        }
        ServerLevel level = server.overworld();
        trip.station(Trip.Kind.AGREEMENT).filter(Trip.Station::raised).map(Agreement::frame).map(frame -> Vec3.atCenterOf(frame.at(0, 3, 0))).ifPresent(stone -> level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.position().closerThan(stone, SEEN_BLOCKS)).stream()
                .filter(player -> !Talks.hears(player) && Ruin.looks(player, stone)).findFirst().ifPresent(player -> read(server, trip)));
    }

    static void read(MinecraftServer server, Trip trip) {
        trip.say("agreement");
        Talk talk = Talk.everywhere(Voice.NARRATOR, server).say(Voice.NARRATOR, "agreement.wayfarer.hundred").say(Voice.NARRATOR, "agreement.wayfarer.signed");
        if (trip.said(Company.FIRST)) {
            talk.say(Voice.WAYFARER, "voice.wayfarer.agreement");
        }
        Talks.start(talk);
    }
}
