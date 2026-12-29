package io.github.roman16.wayfarer.trip;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.roman16.wayfarer.dragon.PassingDragon;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

public final class Jump {
    private static final int AHEAD = 128;
    private static final int BEFORE = 36;
    private static final int LOADED = 64;
    private static final int OWNER = 2;

    private Jump() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        LiteralArgumentBuilder<CommandSourceStack> trip = Commands.literal("trip").requires(source -> source.hasPermission(OWNER));
        for (Trip.Kind kind : Trip.Kind.values()) {
            trip.then(Commands.literal(kind.name().toLowerCase(Locale.ROOT)).executes(context -> station(context.getSource(), context.getSource().getPlayerOrException(), kind)));
        }
        trip.then(Commands.literal("mine").executes(context -> mine(context.getSource(), context.getSource().getPlayerOrException())));
        trip.then(Commands.literal("dragon").executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            PassingDragon.fly(player.serverLevel(), player.position(), player.getLookAngle().multiply(-1, 0, -1).normalize(), () -> {});
            return said(context.getSource(), "the dragon comes from where you look");
        }));
        trip.then(Commands.literal("walk").then(Commands.argument("blocks", IntegerArgumentType.integer(1)).executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            return walk(context.getSource(), player, IntegerArgumentType.getInteger(context, "blocks"));
        })));
        trip.then(Commands.literal("where").executes(context -> {
            Trip state = Trip.of(context.getSource().getServer());
            StringBuilder line = new StringBuilder("begin " + state.begin().toShortString() + ", mine " + state.mine().toShortString() + ", hunt " + state.hunt());
            for (Trip.Kind kind : Trip.Kind.values()) {
                state.station(kind).ifPresent(station -> line.append(", ").append(kind).append(' ').append(station.at().toShortString()).append(station.raised() ? "" : " not yet"));
            }
            return said(context.getSource(), line.toString());
        }));
        return trip;
    }

    private static int said(CommandSourceStack source, String line) {
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static void load(ServerLevel level, BlockPos at) {
        for (int x = SectionPos.blockToSectionCoord(at.getX() - LOADED); x <= SectionPos.blockToSectionCoord(at.getX() + LOADED); x++) {
            for (int z = SectionPos.blockToSectionCoord(at.getZ() - LOADED); z <= SectionPos.blockToSectionCoord(at.getZ() + LOADED); z++) {
                level.getChunk(x, z);
            }
        }
    }

    private static void before(ServerLevel level, ServerPlayer player, BlockPos at, Direction facing) {
        BlockPos spot = at.relative(facing.getOpposite(), BEFORE);
        level.getChunk(new ChunkPos(spot).x, new ChunkPos(spot).z);
        BlockPos feet = Land.ground(level, spot.getX(), spot.getZ()).above();
        player.teleportTo(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, facing.toYRot(), 0);
    }

    private static int station(CommandSourceStack source, ServerPlayer player, Trip.Kind kind) {
        ServerLevel level = player.serverLevel();
        Trip trip = Trip.of(level.getServer());
        Optional<Trip.Station> found = trip.station(kind).filter(Trip.Station::raised);
        if (found.isEmpty()) {
            Vec3 way = player.getLookAngle().multiply(1, 0, 1).normalize();
            found = Way.find(new Land(level), kind, player.position(), way, AHEAD).stream().filter(station -> {
                load(level, station.at());
                return Site.refused(level, kind, station).isEmpty();
            }).findFirst();
            if (found.isEmpty()) {
                source.sendFailure(Component.literal("trip failed: no ground for the " + kind + " ahead"));
                return 0;
            }
            Way.build(level, trip, kind, found.get());
        }
        before(level, player, found.get().at(), found.get().facing());
        return said(source, "the " + kind + " stands at " + found.get().at().toShortString() + " facing " + found.get().facing());
    }

    private static int walk(CommandSourceStack source, ServerPlayer player, int blocks) {
        ServerLevel level = player.serverLevel();
        Vec3 way = Vec3.atCenterOf(Trip.of(level.getServer()).mine()).subtract(player.position()).multiply(1, 0, 1);
        Vec3 to = player.position().add(way.normalize().scale(Math.min(blocks, way.length())));
        level.getChunk(SectionPos.blockToSectionCoord(to.x), SectionPos.blockToSectionCoord(to.z));
        BlockPos feet = Land.ground(level, (int) Math.floor(to.x), (int) Math.floor(to.z)).above();
        player.teleportTo(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, player.getYRot(), player.getXRot());
        return said(source, Math.round(Math.max(0, way.length() - blocks)) + " blocks to go");
    }

    private static int mine(CommandSourceStack source, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Trip trip = Trip.of(level.getServer());
        BlockPos entrance = trip.mine();
        load(level, entrance);
        before(level, player, entrance, Direction.NORTH);
        return said(source, "the mine lies at " + entrance.toShortString());
    }
}
