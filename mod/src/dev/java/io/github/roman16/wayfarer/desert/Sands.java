package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Shards;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class Sands {
    private static final int CAMP_BEFORE = 22;
    private static final int WORM_BEFORE = 40;

    private Sands() {}

    private static int said(CommandSourceStack source, String line) {
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static void go(ServerPlayer player, ServerLevel level, double x, double z, float yaw) {
        level.getChunk(BlockPos.containing(x, 0, z));
        BlockPos feet = Land.ground(level, (int) Math.floor(x), (int) Math.floor(z)).above();
        player.teleportTo(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, yaw, 0);
    }

    public static int edge(CommandSourceStack source, ServerPlayer player) {
        ServerLevel level = source.getServer().overworld();
        BlockPos middle = Desert.of(source.getServer()).middle().orElseThrow();
        Vec3 way = Vec3.atCenterOf(middle).subtract(Vec3.atCenterOf(level.getSharedSpawnPos())).multiply(1, 0, 1).normalize();
        Vec3 at = Vec3.atCenterOf(middle).subtract(way.scale(Balance.get().desert().regionBlocks() * 0.95));
        go(player, level, at.x, at.z, Compasses.yaw(at, Vec3.atCenterOf(middle)));
        return said(source, "the desert's middle lies at " + middle.toShortString());
    }

    public static int worm(CommandSourceStack source, ServerPlayer player) {
        Desert desert = Desert.of(source.getServer());
        go(player, source.getServer().overworld(), desert.x() - WORM_BEFORE, desert.z(), Direction.EAST.toYRot());
        return said(source, "the worm " + Worm.does() + " at " + (int) desert.x() + ", " + (int) desert.z());
    }

    public static int camp(CommandSourceStack source, ServerPlayer player) {
        ServerLevel level = source.getServer().overworld();
        Desert desert = Desert.of(source.getServer());
        if (desert.camp().isEmpty()) {
            go(player, level, desert.x(), desert.z(), 0);
            return said(source, "the Singers look for a rock, ask again");
        }
        BlockPos camp = desert.camp().orElseThrow();
        go(player, level, camp.getX(), camp.getZ() + CAMP_BEFORE, Direction.NORTH.toYRot());
        return said(source, "the camp stands at " + camp.toShortString());
    }

    public static int inside(CommandSourceStack source, ServerPlayer player, int x) {
        ServerLevel level = Belly.level(source.getServer()).orElseThrow();
        int z = (int) Math.round(Inside.middleZ(x));
        level.getChunk(x >> 4, z >> 4);
        player.teleportTo(level, x + 0.5, Inside.floor(x, z) + 1.2, z + 0.5, Direction.EAST.toYRot(), 0);
        return said(source, "inside at " + x);
    }

    public static int village(CommandSourceStack source, ServerPlayer player, int stage) {
        ServerLevel level = source.getServer().overworld();
        Desert desert = Desert.of(source.getServer());
        if (desert.bed().isEmpty()) {
            if (!desert.done()) {
                Shards.grab(level, player.blockPosition(), player, desert, Things.DESERT_SHARD_IN_HAND.get());
            }
            return said(source, "the shard is out, ask again");
        }
        while (desert.village() < stage && desert.village() > 0) {
            Village.grow(level, desert, desert.camp().orElseThrow(), desert.village() + 1);
            desert.grow(0);
        }
        BlockPos fire = desert.village() == 0 ? desert.bed().get().at() : desert.camp().orElseThrow();
        go(player, level, fire.getX(), fire.getZ() + CAMP_BEFORE, Direction.NORTH.toYRot());
        return said(source, "the village stands at " + desert.village());
    }

    public static void forget() {
        Belly.stopped(null);
        Camp.stopped(null);
        Singers.stopped(null);
        Sleep.stopped(null);
        Song.stopped(null);
        Worm.stopped(null);
        Wound.stopped(null);
    }

    public static String where(MinecraftServer server) {
        Desert desert = Desert.of(server);
        return "desert " + desert.middle().map(BlockPos::toShortString).orElse("nowhere") + " " + desert.shard() + ", worm " + Worm.does() + " at " + (int) desert.x() + ", " + (int) desert.z() + ", camp "
                + desert.camp().map(BlockPos::toShortString).orElse("not yet") + ", bed " + desert.bed().map(bed -> bed.at().toShortString()).orElse("not yet") + ", village " + desert.village();
    }
}
