package io.github.roman16.wayfarer.snow;

import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Masons;
import io.github.roman16.wayfarer.trip.Stage;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

final class Tundra {
    private static final int FAR = 190;
    private static final int HIGH = 72;

    final GameTestHelper helper;
    final ServerLevel level;
    final Snow snow;
    final Stage stage;
    final Tarn tarn;

    Tundra(GameTestHelper helper, int time, BlockPos lake, BlockPos glen) {
        this.helper = helper;
        this.stage = new Stage(helper, time);
        this.level = stage.level;
        this.snow = stage.snow;
        this.tarn = new Tarn(stage.middle.offset(lake), stage.middle.offset(glen));
        snow.settle(tarn);
    }

    static Tundra lake(GameTestHelper helper, Vec3i glen) {
        Tundra tundra = new Tundra(helper, Stage.AFTERNOON, BlockPos.ZERO.above(HIGH), new BlockPos(glen));
        tundra.snow.makeGlen();
        tundra.raise(Builders.lake(tundra.snow, tundra.tarn));
        return tundra;
    }

    static Tundra glen(GameTestHelper helper, int time) {
        Tundra tundra = new Tundra(helper, time, new BlockPos(0, 0, FAR), BlockPos.ZERO);
        tundra.snow.makeLake();
        tundra.raise(Builders.glen(tundra.snow, tundra.tarn));
        return tundra;
    }

    private void raise(Masons.Work work) {
        Masons masons = new Masons();
        masons.begin(level, work);
        masons.raise(level, Integer.MAX_VALUE);
    }

    ServerPlayer player(String name, Vec3 at) {
        ServerPlayer player = stage.player(name, at, 0);
        player.setOnGround(true);
        return player;
    }

    Vec3 byHerFire() {
        return Vec3.atBottomCenterOf(Glen.hearth(tarn)).add(Glen.hearthPoints(tarn).yRot(0.7f).scale(-5));
    }

    Map<BlockPos, Integer> spreads(BlockPos from, Predicate<BlockPos> through) {
        Map<BlockPos, Integer> steps = new HashMap<>(Map.of(from, 0));
        Deque<BlockPos> next = new ArrayDeque<>(List.of(from));
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            for (Direction way : Direction.values()) {
                BlockPos to = at.relative(way);
                if (to.closerThan(tarn.lake(), HIGH) && !steps.containsKey(to) && through.test(to)) {
                    steps.put(to, steps.get(at) + 1);
                    next.add(to);
                }
            }
        }
        return steps;
    }

    boolean open(BlockPos at) {
        return level.getBlockState(at).getCollisionShape(level, at).isEmpty();
    }

    boolean airy(BlockPos at) {
        return open(at) && level.getFluidState(at).isEmpty();
    }

    Person she() {
        return FrostFolk.find(level, tarn, Who.SEEKER).orElseThrow();
    }

    void says(ServerPlayer player, String... keys) {
        says(player, List.of(keys));
    }

    private void says(ServerPlayer player, List<String> keys) {
        if (keys.isEmpty()) {
            return;
        }
        String key = "seeker.wayfarer.ask." + keys.getFirst();
        stage.when(() -> Stage.offered(player).contains(key), () -> stage.after(2, () -> {
            Talks.answer(player, Stage.offered(player).indexOf(key));
            stage.after(2, () -> says(player, keys.subList(1, keys.size())));
        }));
    }
}
