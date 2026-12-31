package io.github.roman16.wayfarer.mountain;

import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Land;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class Ridges {
    private static final int ABOVE = 40;

    private Ridges() {}

    private static int said(CommandSourceStack source, String line) {
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static Optional<Peak> settled(CommandSourceStack source) {
        Optional<Peak> peak = Mountains.of(source.getServer()).peak();
        if (peak.isEmpty()) {
            said(source, "the peak is still looked for, ask again");
        }
        return peak;
    }

    private static void go(CommandSourceStack source, ServerPlayer player, Vec3 at, float yaw) {
        player.teleportTo(source.getServer().overworld(), at.x, at.y, at.z, yaw, 0);
    }

    private static void hover(CommandSourceStack source, ServerPlayer player, BlockPos over) {
        player.getAbilities().flying = player.isCreative();
        player.onUpdateAbilities();
        go(source, player, Vec3.atBottomCenterOf(over.above(ABOVE)), player.getYRot());
    }

    public static int library(CommandSourceStack source, ServerPlayer player) {
        return settled(source).map(peak -> {
            if (!Mountains.of(source.getServer()).made()) {
                hover(source, player, peak.base());
                return said(source, "the library goes up, ask again");
            }
            go(source, player, Vec3.atBottomCenterOf(peak.frame().at(0, 1, Peak.TERRACE - 4)), peak.front().getOpposite().toYRot());
            return said(source, "the library stands at " + peak.base().toShortString() + " and looks " + peak.front());
        }).orElse(0);
    }

    public static int way(CommandSourceStack source, ServerPlayer player, int far) {
        return settled(source).map(peak -> {
            int part = Math.min(Trail.parts(peak) - 1, far / Trail.PART);
            if (!Mountains.of(source.getServer()).laid(part)) {
                hover(source, player, Trail.middle(peak, part));
                return said(source, "the way up is laid, ask again");
            }
            Peak.Step step = peak.step(far);
            go(source, player, step.at().add(0, 1.6, 0), Compasses.yaw(Vec3.ZERO, step.along()));
            return said(source, far + " of " + Math.round(peak.length()) + " blocks up");
        }).orElse(0);
    }

    public static int inside(CommandSourceStack source, ServerPlayer player, BlockPos local) {
        return settled(source).map(peak -> {
            go(source, player, Vec3.atBottomCenterOf(peak.frame().at(local.getX(), local.getY(), local.getZ())), player.getYRot());
            return said(source, "in the library, " + peak.front() + " lies outward");
        }).orElse(0);
    }

    public static int cave(CommandSourceStack source, ServerPlayer player, int which) {
        return settled(source).map(peak -> {
            Trail.Cave cave = Trail.cave(source.getServer().overworld(), peak, which - 1);
            go(source, player, Vec3.atBottomCenterOf(cave.middle().relative(cave.mouth(), 5).above()), cave.mouth().getOpposite().toYRot());
            return said(source, "before cave " + which + " at " + cave.middle().toShortString());
        }).orElse(0);
    }

    public static int again(CommandSourceStack source) {
        return settled(source).map(peak -> {
            Library.plan(source.getServer().overworld(), peak).raise(source.getServer().overworld(), Integer.MAX_VALUE);
            Library.furnish(source.getServer().overworld(), peak);
            for (int part = 0; part < Trail.parts(peak); part++) {
                if (Land.loaded(source.getServer().overworld(), Trail.middle(peak, part), Trail.PART)) {
                    Trail.plan(source.getServer().overworld(), peak, part).raise(source.getServer().overworld(), Integer.MAX_VALUE);
                }
            }
            return said(source, "the library is as new");
        }).orElse(0);
    }

    public static String where(MinecraftServer server) {
        Mountains mountains = Mountains.of(server);
        return "library " + mountains.peak().map(peak -> peak.base().toShortString() + " looks " + peak.front() + ", foot " + peak.foot().toShortString() + ", way " + Math.round(peak.length())).orElse("nowhere") + (mountains.made() ? "" : " not yet") + " shard " + mountains.shard() + " guest "
                + mountains.guest().map(Enum::name).orElse("nobody") + (mountains.guestHere() ? " here" : "");
    }
}
