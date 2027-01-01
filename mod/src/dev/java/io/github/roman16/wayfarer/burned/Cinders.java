package io.github.roman16.wayfarer.burned;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.roman16.wayfarer.burned.BurnedTown.Stands;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class Cinders {
    private static final int ABOVE = 60;
    private static final int AFTER = 5;

    private Cinders() {}

    public static LiteralArgumentBuilder<CommandSourceStack> into(LiteralArgumentBuilder<CommandSourceStack> burned) {
        return burned.executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), frame -> ground(level(context.getSource()), frame.at(0, 0, Streets.WALL + 14)), Frame::origin))
                .then(Commands.literal("square").executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), frame -> ground(level(context.getSource()), frame.at(0, 0, 18)), frame -> frame.at(0, 6, 0))))
                .then(Commands.literal("hall").executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), Belfry::hall, frame -> Belfry.rope(frame))))
                .then(Commands.literal("top").executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), frame -> frame.at(2, Belfry.TOP + 1, 4), frame -> frame.at(0, Belfry.TOP + 3, 0))))
                .then(Commands.literal("home").then(Commands.argument("lot", IntegerArgumentType.integer(0, 19)).executes(context -> {
                    Lot lot = Lot.homes().get(IntegerArgumentType.getInteger(context, "lot"));
                    return go(context.getSource(), context.getSource().getPlayerOrException(), frame -> lot.frame(frame).at(0, 1, lot.deep() - 1), frame -> lot.frame(frame).at(0, 1, -lot.deep()));
                })))
                .then(Commands.literal("rises").executes(context -> {
                    BurnedTown town = BurnedTown.of(context.getSource().getServer());
                    town.rise(AFTER, 0);
                    return said(context.getSource(), "its beam stands from now on");
                }))
                .then(Commands.literal("soft").then(Commands.argument("times", IntegerArgumentType.integer(1, 2)).executes(context -> {
                    BurnedTown town = BurnedTown.of(context.getSource().getServer());
                    while (town.soft() < IntegerArgumentType.getInteger(context, "times")) {
                        town.soften();
                    }
                    return said(context.getSource(), "the bell is as soft as " + town.soft());
                })))
                .then(Commands.literal("truth").executes(context -> {
                    Truth.of(context.getSource().getServer()).know();
                    return said(context.getSource(), "you know whose voice it is");
                }));
    }

    private interface Spot {
        BlockPos in(Frame town);
    }

    private static ServerLevel level(CommandSourceStack source) {
        return source.getServer().overworld();
    }

    private static BlockPos ground(ServerLevel level, BlockPos at) {
        level.getChunkAt(at);
        return Rounds.ground(level, at);
    }

    private static int said(CommandSourceStack source, String line) {
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static int go(CommandSourceStack source, ServerPlayer player, Spot spot, Spot looks) {
        BurnedTown town = BurnedTown.of(source.getServer());
        if (town.place().isEmpty()) {
            return said(source, "the burned town is still looked for, ask again");
        }
        Frame frame = town.place().get();
        if (town.built().isEmpty()) {
            player.getAbilities().flying = player.isCreative();
            player.onUpdateAbilities();
            player.teleportTo(level(source), frame.origin().getX(), frame.origin().getY() + ABOVE, frame.origin().getZ(), 0, 80);
            return said(source, "the burned town goes up, ask again");
        }
        Vec3 at = Vec3.atBottomCenterOf(spot.in(frame));
        player.teleportTo(level(source), at.x, at.y, at.z, Compasses.yaw(at, Vec3.atCenterOf(looks.in(frame))), 0);
        return said(source, where(source.getServer()));
    }

    public static int again(CommandSourceStack source) {
        BurnedTown town = BurnedTown.of(source.getServer());
        Optional<Frame> frame = town.built().filter(place -> Land.loaded(level(source), place.origin(), Streets.FLAT));
        if (frame.isEmpty()) {
            return said(source, "the burned town is not loaded");
        }
        Builders.middle(level(source), town, frame.get(), town.stands() == Stands.TOWN).raise(level(source), Integer.MAX_VALUE);
        return said(source, "the burned town is as new");
    }

    public static String where(MinecraftServer server) {
        BurnedTown town = BurnedTown.of(server);
        return "burned town " + town.place().map(frame -> frame.origin().toShortString() + " looks " + frame.front()).orElse("nowhere") + " " + town.stands() + " shard " + town.shard() + " soft " + town.soft() + (town.fallen() ? " fallen" : "") + " houses " + town.houses() + (Truth.of(server).known() ? " known" : "");
    }

    public static void forget() {
        Builders.forget();
        Luring.forget();
        Surveyors.forget();
    }
}
