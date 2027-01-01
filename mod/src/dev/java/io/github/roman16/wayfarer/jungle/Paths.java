package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.trip.Land;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public final class Paths {
    private static final int ABOVE = 60;
    private static final int BEFORE = 20;

    private Paths() {}

    private static int said(CommandSourceStack source, String line) {
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static Optional<Grounds> ready(CommandSourceStack source, ServerPlayer player) {
        Jungle jungle = Jungle.of(source.getServer());
        if (jungle.made()) {
            return jungle.grounds();
        }
        if (jungle.grounds().isEmpty()) {
            said(source, "the place for the temple is still looked for, ask again");
            return Optional.empty();
        }
        BlockPos base = jungle.grounds().get().base();
        player.getAbilities().flying = player.isCreative();
        player.onUpdateAbilities();
        player.teleportTo(source.getServer().overworld(), base.getX() + 0.5, base.getY() + ABOVE, base.getZ() + 0.5, 0, 60);
        said(source, "the temple goes up, ask again");
        return Optional.empty();
    }

    public static int temple(CommandSourceStack source, ServerPlayer player) {
        return ready(source, player).map(grounds -> {
            Vec3 at = grounds.at(0, 0, 0, Grounds.EDGE + BEFORE);
            BlockPos ground = Land.ground(source.getServer().overworld(), (int) Math.floor(at.x), (int) Math.floor(at.z)).above();
            player.teleportTo(source.getServer().overworld(), at.x, ground.getY(), at.z, grounds.front().getOpposite().toYRot(), 0);
            return said(source, "the temple stands at " + grounds.base().toShortString() + " and looks " + grounds.front());
        }).orElse(0);
    }

    public static int room(CommandSourceStack source, ServerPlayer player, int room) {
        return ready(source, player).map(grounds -> {
            Jungle.of(source.getServer()).reach(player.getUUID(), room - 1);
            Revels.rope(player);
            Vec3 at = room > Grounds.ROOMS ? grounds.at(0, 0, Grounds.TOP + 1, 5) : grounds.start(room - 1);
            player.teleportTo(source.getServer().overworld(), at.x, at.y, at.z, room > Grounds.ROOMS ? grounds.front().getOpposite().toYRot() : grounds.startYaw(room - 1), 0);
            return said(source, room > Grounds.ROOMS ? "at the top" : "before room " + room);
        }).orElse(0);
    }

    public static int spot(CommandSourceStack source, ServerPlayer player, int room, BlockPos local) {
        return ready(source, player).map(grounds -> {
            Vec3 at = grounds.at(room - 1, local.getX(), local.getY(), local.getZ());
            player.teleportTo(source.getServer().overworld(), at.x, at.y, at.z, player.getYRot(), player.getXRot());
            return said(source, "at " + BlockPos.containing(at).toShortString() + ", " + grounds.side(room - 1).front() + " lies outward");
        }).orElse(0);
    }

    public static int again(CommandSourceStack source) {
        Jungle jungle = Jungle.of(source.getServer());
        Grounds grounds = jungle.grounds().orElseThrow();
        Temple.plan(source.getServer().overworld(), grounds).raise(source.getServer().overworld(), Integer.MAX_VALUE);
        Folk.find(source.getServer().overworld(), grounds, Person.Who.CAPTAIN).ifPresent(Person::discard);
        return said(source, "the temple is as new");
    }

    public static String where(MinecraftServer server) {
        Jungle jungle = Jungle.of(server);
        return "temple " + jungle.grounds().map(grounds -> grounds.base().toShortString() + (jungle.made() ? "" : " not yet")).orElse("nowhere") + " shard " + jungle.shard() + " captain " + jungle.captain();
    }

    public static void helped(Jungle jungle, CompoundTag given) {
        jungle.captain(Jungle.Captive.GONE);
        jungle.put(given);
    }

    public static void forget() {
        Captain.forget();
        Course.forget();
        Drums.forget();
    }
}
