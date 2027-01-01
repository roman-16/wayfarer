package io.github.roman16.wayfarer.snow;

import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Masons;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class Drifts {
    private static final int ABOVE = 40;

    private Drifts() {}

    private static int said(CommandSourceStack source, String line) {
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static Optional<Tarn> settled(CommandSourceStack source) {
        Optional<Tarn> tarn = Snow.of(source.getServer()).tarn();
        if (tarn.isEmpty()) {
            said(source, "the lake is still looked for, ask again");
        }
        return tarn;
    }

    private static void go(CommandSourceStack source, ServerPlayer player, Vec3 at, Vec3 towards) {
        player.teleportTo(source.getServer().overworld(), at.x, at.y, at.z, Compasses.yaw(at, towards), 10);
    }

    private static int hover(CommandSourceStack source, ServerPlayer player, BlockPos over, String line) {
        player.getAbilities().flying = player.isCreative();
        player.onUpdateAbilities();
        go(source, player, Vec3.atBottomCenterOf(over.above(ABOVE)), Vec3.atCenterOf(over));
        return said(source, line);
    }

    public static int lake(CommandSourceStack source, ServerPlayer player) {
        return settled(source).map(tarn -> {
            if (Snow.of(source.getServer()).lake().isEmpty()) {
                return hover(source, player, tarn.lake(), "the lake is dug, ask again");
            }
            Vec3 fire = Vec3.atBottomCenterOf(tarn.shore());
            go(source, player, fire.subtract(tarn.points(0).scale(5)).add(0, 1, 0), fire);
            return said(source, "the lake lies at " + tarn.lake().toShortString() + ", its first fire at " + tarn.shore().toShortString());
        }).orElse(0);
    }

    public static int glen(CommandSourceStack source, ServerPlayer player) {
        return settled(source).map(tarn -> {
            if (Snow.of(source.getServer()).glen().isEmpty()) {
                return hover(source, player, tarn.glen(), "the valley goes up, ask again");
            }
            Vec3 fire = Vec3.atBottomCenterOf(Glen.hearth(tarn));
            go(source, player, fire.add(Glen.hearthPoints(tarn).scale(9)).add(0, 1, 0), fire);
            return said(source, "the valley lies at " + tarn.glen().toShortString() + ", her fire at " + Glen.hearth(tarn).toShortString());
        }).orElse(0);
    }

    public static int den(CommandSourceStack source, ServerPlayer player, int which) {
        return settled(source).map(tarn -> {
            boolean last = which >= Tarn.FIRES;
            BlockPos at = last ? tarn.chamber().above() : tarn.den(which).floor().above();
            go(source, player, Vec3.atBottomCenterOf(last ? at.offset(4, 0, 0) : at), Vec3.atCenterOf(last ? tarn.shard() : tarn.fire(which)));
            return said(source, last ? "beside the shard" : "in den " + which + " at " + at.toShortString());
        }).orElse(0);
    }

    public static int again(CommandSourceStack source) {
        ServerLevel level = source.getServer().overworld();
        return settled(source).map(tarn -> {
            Snow snow = Snow.of(source.getServer());
            for (Masons.Work work : List.of(Builders.glen(snow, tarn), Builders.lake(snow, tarn))) {
                if (Land.loaded(level, work.middle(), work.reach())) {
                    Masons masons = new Masons();
                    masons.begin(level, work);
                    masons.raise(level, Integer.MAX_VALUE);
                }
            }
            return said(source, "the snow is as new");
        }).orElse(0);
    }

    public static String where(MinecraftServer server) {
        Snow snow = Snow.of(server);
        return "snow " + snow.tarn().map(tarn -> "lake " + tarn.lake().toShortString() + (snow.lake().isEmpty() ? " not yet" : "") + ", valley " + tarn.glen().toShortString() + (snow.glen().isEmpty() ? " not yet" : "")).orElse("nowhere") + " shard " + snow.shard() + (snow.green() ? " green" : " white") + " told " + snow.told();
    }

    public static void forget() {
        Builders.stopped(null);
        Cold.stopped(null);
        Thaw.stopped(null);
        Winters.stopped(null);
    }
}
