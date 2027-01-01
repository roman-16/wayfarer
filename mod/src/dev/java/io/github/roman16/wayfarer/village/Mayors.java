package io.github.roman16.wayfarer.village;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Masons;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class Mayors {
    private static final int LOADED = 7;
    private static final int MORNING = 1000;
    private static final int NIGHT = 14400;

    private Mayors() {}

    public static LiteralArgumentBuilder<CommandSourceStack> into(LiteralArgumentBuilder<CommandSourceStack> village) {
        return village.then(Commands.literal("grow").executes(context -> grow(context.getSource())))
                .then(Commands.literal("night").executes(context -> night(context.getSource())))
                .then(Commands.literal("square").executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), frame -> Rounds.ground(context.getSource().getServer().overworld(), frame.at(-3, 0, 11)), frame -> Plan.desk(frame))))
                .then(Commands.literal("cart").executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), frame -> Rounds.ground(context.getSource().getServer().overworld(), Plan.road(frame).relative(frame.back(), 16)), frame -> Village.of(context.getSource().getServer()).cart().origin())))
                .then(Commands.literal("field").executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), frame -> Rounds.ground(context.getSource().getServer().overworld(), frame.at(Plan.FIELD_OUT - Plan.FIELD - 4, 0, 0)), Plan::field)))
                .then(Commands.literal("tower").executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), frame -> Plan.tower(frame).at(0, Plan.TOWER_TOP + 1, 1), Plan::gap)))
                .then(Commands.literal("own").executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), frame -> Plan.ownFire(frame).relative(Plan.own(frame).front(), 3), frame -> Plan.own(frame).origin().above())));
    }

    private interface Spot {
        BlockPos in(Frame village);
    }

    private static int said(CommandSourceStack source, String line) {
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static int go(CommandSourceStack source, ServerPlayer player, Spot spot, Spot looks) {
        Village village = Village.of(source.getServer());
        if (village.standing().isEmpty()) {
            return said(source, "the village still goes up, ask again");
        }
        Frame frame = village.standing().get();
        ChunkPos.rangeClosed(new ChunkPos(frame.origin()), LOADED).forEach(chunk -> source.getServer().overworld().getChunk(chunk.x, chunk.z));
        Vec3 at = Vec3.atBottomCenterOf(spot.in(frame));
        player.teleportTo(source.getServer().overworld(), at.x, at.y, at.z, Compasses.yaw(at, Vec3.atCenterOf(looks.in(frame))), 5);
        return said(source, where(source.getServer()));
    }

    private static int grow(CommandSourceStack source) {
        Village village = Village.of(source.getServer());
        ServerLevel level = source.getServer().overworld();
        if (village.size() == Village.Size.TOWER) {
            return said(source, "the village is as big as it gets");
        }
        village.helped(level.getDayTime());
        level.setDayTime((level.getDayTime() / Level.TICKS_PER_DAY + 1) * Level.TICKS_PER_DAY + MORNING);
        return said(source, "the " + village.size().next() + " goes up");
    }

    private static int night(CommandSourceStack source) {
        ServerLevel level = source.getServer().overworld();
        Village village = Village.of(source.getServer());
        village.doom(level.getDayTime() / Level.TICKS_PER_DAY);
        level.setDayTime(level.getDayTime() / Level.TICKS_PER_DAY * Level.TICKS_PER_DAY + NIGHT);
        return said(source, "the dragon comes tonight");
    }

    public static int again(CommandSourceStack source) {
        ServerLevel level = source.getServer().overworld();
        Village village = Village.of(source.getServer());
        return village.standing().map(frame -> {
            for (Masons.Work work : new Masons.Work[] {Founders.village(village, frame), Founders.field(village, frame), Founders.road(village, frame)}) {
                if (Land.loaded(level, work.middle(), work.reach())) {
                    Masons masons = new Masons();
                    masons.begin(level, work);
                    masons.raise(level, Integer.MAX_VALUE);
                }
            }
            for (Village.Size size : Village.Size.values()) {
                if (size.ordinal() <= village.size().ordinal()) {
                    Plan.grown(frame, size).raise(level, Integer.MAX_VALUE);
                }
            }
            return said(source, "the village is as new");
        }).orElse(0);
    }

    public static String where(MinecraftServer server) {
        Village village = Village.of(server);
        return "village " + village.place().map(frame -> frame.origin().toShortString() + " facing " + frame.front()).orElse("nowhere") + " " + village.size() + (village.builds() ? " builds" : "") + (village.helps() ? " waits for help" : "") + (village.content() ? " content" : "") + (village.burned() ? " burned" : "") + (village.boarDead() ? " boar dead" : "");
    }

    public static void forget() {
        DragonNight.forget();
        Founders.forget();
    }
}
