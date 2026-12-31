package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Masons;
import io.github.roman16.wayfarer.trip.Stage;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

final class Glade {
    private static final int HIGH = 18;

    final Grounds grounds;
    final GameTestHelper helper;
    final Jungle jungle;
    final ServerLevel level;
    final Stage stage;

    Glade(GameTestHelper helper, Direction front) {
        this.helper = helper;
        this.stage = new Stage(helper, Stage.AFTERNOON);
        this.jungle = stage.jungle;
        this.level = stage.level;
        this.grounds = new Grounds(stage.middle.above(HIGH), front);
        jungle.settle(grounds);
        Masons masons = new Masons();
        masons.begin(level, Builders.work(jungle, grounds));
        masons.raise(level, Integer.MAX_VALUE);
    }

    Glade(GameTestHelper helper) {
        this(helper, Direction.SOUTH);
    }

    Vec3 in(int room, double along, double out) {
        return grounds.at(room, along, Grounds.floor(room) + 1, out);
    }

    Vec3 before() {
        return grounds.at(0, Grounds.DOOR, 1, Grounds.EDGE + 6);
    }

    Vec3 top() {
        return grounds.at(0, 0, Grounds.TOP + 1, 4);
    }

    ServerPlayer player(String name, Vec3 at) {
        ServerPlayer player = stage.player(name, at, 0);
        player.setOnGround(true);
        return player;
    }

    void answers(ServerPlayer player, String key) {
        stage.when(() -> Stage.offered(player).contains(key), () -> stage.after(2, () -> Talks.answer(player, Stage.offered(player).indexOf(key))));
    }

    boolean muddy(ServerPlayer player) {
        Grounds.Local local = grounds.local(0, player.position());
        return Math.abs(local.along() + Grounds.DOOR) < 3 && local.out() > Grounds.EDGE + 2;
    }

    int room(ServerPlayer player) {
        return grounds.corner(player.position()).orElse(-1);
    }
}
