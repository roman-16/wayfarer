package io.github.roman16.wayfarer.coast;

import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.trip.Stage;
import io.github.roman16.wayfarer.trip.Works;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class Bay {
    private static final int CLIFF = 76;
    private static final int DEEP = 12;
    private static final int LAND = 65;
    private static final int LONG = 116;
    private static final int SHORE = 48;
    private static final int WIDE = 40;

    final Coast coast;
    final GameTestHelper helper;
    final Hollow hollow;
    final ServerLevel level;
    final Stage stage;

    Bay(GameTestHelper helper, int time) {
        this.helper = helper;
        this.stage = new Stage(helper, time);
        this.coast = stage.coast;
        this.level = stage.level;
        BlockPos middle = stage.middle.atY(Hollow.SEA - DEEP).offset(-32, 0, 0);
        this.hollow = new Hollow(middle, middle.offset(CLIFF, LAND - middle.getY(), 0), SHORE);
        for (int x = -WIDE; x <= LONG; x++) {
            for (int z = -WIDE; z <= WIDE; z++) {
                boolean land = x >= SHORE;
                for (int y = middle.getY() - 2; y <= LAND; y++) {
                    Block block = land ? y == LAND ? Blocks.GRASS_BLOCK : Blocks.DIRT : y <= middle.getY() ? Blocks.SAND : y <= Hollow.SEA ? Blocks.WATER : Blocks.AIR;
                    level.setBlock(middle.offset(x, 0, z).atY(y), block.defaultBlockState(), Works.FLAGS);
                }
                level.setBlock(middle.offset(x, -3, z), Blocks.STONE.defaultBlockState(), Works.FLAGS);
            }
        }
        coast.settle(hollow);
        Harbour.begin(level, hollow);
        Harbour.raise(level, coast, hollow, Integer.MAX_VALUE);
    }

    Vec3 below(double along) {
        return hollow.line(along, 0);
    }

    Vec3 above(double aside) {
        Vec3 at = hollow.line(hollow.length() + 4, aside);
        return new Vec3(at.x, LAND + 1, at.z);
    }

    BlockPos plot(int each) {
        return coast.plots().get(each).above();
    }

    List<Person> folk() {
        return Folk.all(level, hollow);
    }

    long wet() {
        return column().filter(at -> !level.getFluidState(at).isEmpty()).count();
    }

    long air() {
        return column().filter(level::isEmptyBlock).count();
    }

    private Stream<BlockPos> column() {
        BlockPos middle = hollow.middle();
        return BlockPos.betweenClosedStream(middle.offset(-30, 1, -30), middle.offset(SHORE - 2, DEEP, 30)).filter(at -> hollow.holds(at.getX() + 0.5, at.getZ() + 0.5) && at.getY() > (hollow.out(at.getX() + 0.5, at.getZ() + 0.5) < 1 ? middle.getY() : hollow.slope(hollow.along(at.getX() + 0.5, at.getZ() + 0.5))));
    }

    void take(ServerPlayer player) {
        Tide.touch(level, Harbour.shard(hollow), player);
        stage.after(20, () -> Tide.touch(level, Harbour.shard(hollow), player));
    }

    void hurry() {
        stage.each(() -> {
            if (coast.falling() && coast.fallen() > 0) {
                coast.fall(coast.fallen() + 0.01, coast.fallenDay());
            }
        });
    }
}
