package io.github.roman16.wayfarer.coast;

import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Works;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class Cliffs {
    private static final int DEEP = 6;
    private static final int WIDE = 7;

    private Cliffs() {}

    private static int said(CommandSourceStack source, String line) {
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static boolean ready(CommandSourceStack source, ServerPlayer player) {
        Coast coast = Coast.of(source.getServer());
        ServerLevel level = source.getServer().overworld();
        if (coast.made()) {
            return true;
        }
        if (coast.hollow().isEmpty()) {
            said(source, "the place for the village is still looked for, ask again");
            return false;
        }
        BlockPos cliff = coast.hollow().get().cliff();
        player.getAbilities().flying = player.isCreative();
        player.onUpdateAbilities();
        player.teleportTo(level, cliff.getX() + 0.5, cliff.getY() + 30, cliff.getZ() + 0.5, 0, 60);
        said(source, "the village goes up, ask again");
        return false;
    }

    private static void go(ServerPlayer player, Vec3 at, Vec3 looks) {
        player.teleportTo(player.server.overworld(), at.x, at.y, at.z, Compasses.yaw(at, looks), 0);
    }

    public static int coast(CommandSourceStack source, ServerPlayer player) {
        if (!ready(source, player)) {
            return 0;
        }
        ServerLevel level = source.getServer().overworld();
        Hollow hollow = Coast.of(source.getServer()).hollow().orElseThrow();
        BlockPos fire = Harbour.cliffFire(level, hollow);
        go(player, Vec3.atBottomCenterOf(Land.ground(level, fire.getX() + 2, fire.getZ() + 2).above()), Vec3.atCenterOf(hollow.middle()));
        return said(source, "the cliff's fire burns at " + fire.toShortString() + ", the village lies at " + hollow.middle().toShortString());
    }

    public static int below(CommandSourceStack source, ServerPlayer player, int along) {
        if (!ready(source, player)) {
            return 0;
        }
        Hollow hollow = Coast.of(source.getServer()).hollow().orElseThrow();
        Vec3 at = hollow.line(Math.min(along, hollow.shore() - 2), 0);
        go(player, new Vec3(at.x, (along < Hollow.RADIUS ? hollow.middle().getY() : hollow.slope(along)) + 1, at.z), Vec3.atCenterOf(hollow.middle()));
        return said(source, "on the path, " + along + " blocks from the table");
    }

    public static int house(CommandSourceStack source, int beds) {
        ServerLevel level = source.getServer().overworld();
        Coast coast = Coast.of(source.getServer());
        BlockPos plot = coast.plots().stream().filter(at -> Huts.free(level, at)).findFirst().orElseThrow();
        house(level, plot.above(), beds);
        return said(source, "a house for " + beds + " stands at " + plot.toShortString());
    }

    static void house(ServerLevel level, BlockPos middle, int beds) {
        BlockPos corner = middle.offset(-WIDE / 2, 0, -DEEP / 2);
        for (int x = 0; x < WIDE; x++) {
            for (int z = 0; z < DEEP; z++) {
                boolean edge = x == 0 || z == 0 || x == WIDE - 1 || z == DEEP - 1;
                for (int y = -1; y <= 3; y++) {
                    boolean window = y == 1 && edge && x == 1;
                    Block block = y == -1 || y == 3 ? Blocks.OAK_PLANKS : window ? Blocks.GLASS_PANE : edge ? Blocks.BIRCH_PLANKS : Blocks.AIR;
                    level.setBlock(corner.offset(x, y, z), block.defaultBlockState(), Block.UPDATE_ALL);
                }
                Works.foot(level, corner.offset(x, -1, z), Blocks.COBBLESTONE.defaultBlockState());
            }
        }
        Sketch sketch = new Sketch();
        sketch.door(corner.offset(WIDE / 2, 0, DEEP - 1), Direction.SOUTH, Blocks.SPRUCE_DOOR);
        for (int bed = 0; bed < beds; bed++) {
            sketch.bed(corner.offset(1 + bed * 2, 0, 2), Direction.NORTH, Blocks.WHITE_BED);
        }
        sketch.set(corner.offset(WIDE / 2, 2, 3), Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        sketch.raise(level, Integer.MAX_VALUE);
    }

    public static int fall(CommandSourceStack source, ServerPlayer player) {
        Coast coast = Coast.of(source.getServer());
        if (!coast.made() || coast.done()) {
            return said(source, "coast failed: there is no shard to take");
        }
        Tide.take(source.getServer().overworld(), Harbour.shard(coast.hollow().orElseThrow()), player);
        return said(source, "the sea comes in");
    }

    public static String where(MinecraftServer server) {
        Coast coast = Coast.of(server);
        return "coast " + coast.hollow().map(hollow -> hollow.middle().toShortString() + " cliff " + hollow.cliff().toShortString() + " shore " + hollow.shore()).orElse("nowhere yet") + " " + coast.shard() + (coast.made() ? ", made" : "") + ", fallen " + coast.fallen()
                + ", moved " + List.of(Family.values()).stream().filter(coast::moved).toList() + ", lacks " + Moving.lacks() + ", settled " + coast.isSettled() + ", pond " + coast.pond() + ", bertha " + Bertha.near(server.overworld()).map(bertha -> bertha.blockPosition().toShortString()).orElse("away");
    }

    public static void forget() {
        Rounds.forget();
        Harbour.stopped(null);
        Moving.stopped(null);
        Shores.stopped(null);
        Speech.stopped(null);
        Tide.stopped(null);
    }
}
