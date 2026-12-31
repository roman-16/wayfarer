package io.github.roman16.wayfarer.mountain;

import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Masons;
import io.github.roman16.wayfarer.trip.Stage;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

final class Heights {
    private static final int FAR = 120;
    private static final int HIGH = 40;

    final GameTestHelper helper;
    final ServerLevel level;
    final Mountains mountains;
    final Peak peak;
    final Stage stage;

    Heights(GameTestHelper helper, int time) {
        this.helper = helper;
        this.stage = new Stage(helper, time);
        this.level = stage.level;
        this.mountains = stage.mountains;
        BlockPos base = stage.middle.above(HIGH);
        this.peak = new Peak(base, Direction.SOUTH, List.of(base.offset(0, -HIGH, FAR), base.offset(0, -28, 92), base.offset(16, -21, 92), base.offset(16, -14, 76), base.offset(0, -7, 76), base.offset(0, 0, 60), base.relative(Direction.SOUTH, Peak.TERRACE)));
        mountains.settle(peak);
        Masons masons = new Masons();
        masons.begin(level, Builders.library(mountains, peak));
        masons.raise(level, Integer.MAX_VALUE);
    }

    Vec3 in(double right, double up, double out) {
        return Vec3.atBottomCenterOf(peak.frame().at(0, 0, 0)).add(-right, up, out);
    }

    ServerPlayer player(String name, Vec3 at) {
        ServerPlayer player = stage.player(name, at, 180);
        player.setOnGround(true);
        return player;
    }

    void lay() {
        for (int part = 0; part < Trail.parts(peak); part++) {
            Masons masons = new Masons();
            masons.begin(level, Builders.trail(mountains, peak, part));
            masons.raise(level, Integer.MAX_VALUE);
        }
    }

    Person librarian() {
        return Librarian.find(level, peak, Person.Who.LIBRARIAN).orElseThrow();
    }

    void answers(ServerPlayer player, String... keys) {
        answers(player, List.of(keys));
    }

    private void answers(ServerPlayer player, List<String> keys) {
        if (keys.isEmpty()) {
            return;
        }
        stage.when(() -> Stage.offered(player).contains(keys.getFirst()), () -> stage.after(2, () -> {
            Talks.answer(player, Stage.offered(player).indexOf(keys.getFirst()));
            stage.after(2, () -> answers(player, keys.subList(1, keys.size())));
        }));
    }
}
