package io.github.roman16.wayfarer.castle;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.roman16.wayfarer.gift.Flight;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Scenes;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Heralds {
    private static final int ABOVE = 90;
    private static final int AFTER = 7;

    private Heralds() {}

    public static LiteralArgumentBuilder<CommandSourceStack> into(LiteralArgumentBuilder<CommandSourceStack> castle) {
        return castle.executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), frame -> frame.at(0, Hill.height(0, 98) + 1, 98), frame -> frame.at(0, 12, 0)))
                .then(Commands.literal("market").executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), frame -> Market.well(frame).relative(frame.front().getOpposite(), 4), Market::well)))
                .then(Commands.literal("bakery").executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), frame -> House.of(House.Use.BAKERY).step(frame).relative(House.of(House.Use.BAKERY).front(frame), 2), frame -> House.of(House.Use.BAKERY).frame(frame).origin().above())))
                .then(Commands.literal("inn").executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), frame -> House.of(House.Use.INN).step(frame).relative(House.of(House.Use.INN).front(frame), 2), frame -> House.of(House.Use.INN).frame(frame).origin().above())))
                .then(Commands.literal("court").executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), frame -> frame.at(0, Hill.PLAZA + 1, 16), frame -> frame.at(0, Hill.PLAZA + 3, 0))))
                .then(Commands.literal("hall").executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), frame -> frame.at(3, Hill.PLAZA + 1, 8), Keep::seat)))
                .then(Commands.literal("floor").then(Commands.argument("floor", IntegerArgumentType.integer(0, 2)).executes(context -> {
                    int floor = IntegerArgumentType.getInteger(context, "floor");
                    return go(context.getSource(), context.getSource().getPlayerOrException(), frame -> frame.at(6, Keep.floor(floor) + 1, -6), frame -> frame.at(-9, Keep.floor(floor) + 1, -3));
                })))
                .then(Commands.literal("top").executes(context -> go(context.getSource(), context.getSource().getPlayerOrException(), Keep::show, frame -> frame.at(0, Keep.floor(5), 60))))
                .then(Commands.literal("home").then(Commands.argument("home", IntegerArgumentType.integer(0, 200)).executes(context -> {
                    House house = House.all().get(Math.min(House.all().size() - 1, IntegerArgumentType.getInteger(context, "home")));
                    return go(context.getSource(), context.getSource().getPlayerOrException(), frame -> house.frame(frame).at(1, 1, 1), frame -> house.frame(frame).at(-1, 1, -3));
                })))
                .then(Commands.literal("rises").executes(context -> {
                    Castle.of(context.getSource().getServer()).rise(AFTER, 0);
                    return said(context.getSource(), "its beam stands from now on");
                }))
                .then(Commands.literal("lord").executes(context -> {
                    ServerLevel level = level(context.getSource());
                    Castle state = Castle.of(context.getSource().getServer());
                    return state.lived().flatMap(town -> level.getEntitiesOfClass(Person.class, new AABB(town.origin()).inflate(120), person -> person.who() == Who.LORD).stream().findFirst()).map(lord -> {
                        ServerPlayer player = context.getSource().getPlayer();
                        Vec3 at = IntStream.of(0, 90, -90, 180).mapToObj(turn -> lord.position().add(Vec3.directionFromRotation(0, lord.getYRot() + turn).scale(2)).with(Direction.Axis.Y, Math.ceil(lord.getY() - 0.6))).filter(spot -> level.noCollision(player.getDimensions(Pose.STANDING).makeBoundingBox(spot))).findFirst().orElse(lord.position());
                        player.teleportTo(level, at.x, at.y, at.z, Compasses.yaw(at, lord.position()), (float) -Math.toDegrees(Math.atan2(lord.getEyeY() - at.y - player.getEyeHeight(), 2)));
                        return said(context.getSource(), "the lord, " + Court.hour(level, state));
                    }).orElseGet(() -> said(context.getSource(), "the lord is away, " + Court.hour(level, state)));
                }))
                .then(Commands.literal("supped").executes(context -> {
                    Castle.of(context.getSource().getServer()).sups(level(context.getSource()).getDayTime() - Level.TICKS_PER_DAY);
                    return said(context.getSource(), "you had supper with the lord yesterday");
                }))
                .then(Commands.literal("man").executes(context -> {
                    Trip.of(context.getSource().getServer()).say(Scenes.SAVED);
                    return said(context.getSource(), "the man in grey is saved, so the guards change");
                }))
                .then(Commands.literal("crown").executes(context -> {
                    Court.hands(context.getSource().getPlayerOrException());
                    return said(context.getSource(), "the crown is yours");
                }))
                .then(Commands.literal("flight").executes(context -> {
                    Flight.begins(context.getSource().getPlayerOrException());
                    return said(context.getSource(), "you fall asleep");
                }))
                .then(Commands.literal("fate").then(Commands.literal("spared").executes(context -> fate(context.getSource(), Castle.Fate.SPARED))).then(Commands.literal("leaving").executes(context -> fate(context.getSource(), Castle.Fate.LEAVING))));
    }

    public static void spares(MinecraftServer server) {
        Castle castle = Castle.of(server);
        if (castle.fate() == Castle.Fate.ASKED) {
            castle.fate(Castle.Fate.SPARED, server.overworld().getDayTime());
        }
    }

    private static int fate(CommandSourceStack source, Castle.Fate fate) {
        Castle castle = Castle.of(source.getServer());
        castle.take();
        castle.give();
        castle.fate(fate, level(source).getDayTime());
        return said(source, "the town's fate is " + fate + " since today");
    }

    private interface Spot {
        BlockPos in(Frame town);
    }

    private static ServerLevel level(CommandSourceStack source) {
        return source.getServer().overworld();
    }

    private static int said(CommandSourceStack source, String line) {
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static int go(CommandSourceStack source, ServerPlayer player, Spot spot, Spot looks) {
        Castle castle = Castle.of(source.getServer());
        if (castle.place().isEmpty()) {
            return said(source, "the castle's place is still looked for, ask again");
        }
        Frame town = castle.place().get();
        if (castle.standing().isEmpty()) {
            player.getAbilities().flying = player.isCreative();
            player.onUpdateAbilities();
            player.teleportTo(level(source), town.origin().getX(), town.origin().getY() + ABOVE, town.origin().getZ(), 0, 80);
            return said(source, "the castle goes up, ask again");
        }
        Vec3 at = Vec3.atBottomCenterOf(spot.in(town));
        player.teleportTo(level(source), at.x, at.y, at.z, Compasses.yaw(at, Vec3.atCenterOf(looks.in(town))), 0);
        return said(source, where(source.getServer()));
    }

    public static int again(CommandSourceStack source) {
        Castle castle = Castle.of(source.getServer());
        Optional<Frame> town = castle.standing().filter(place -> Land.loaded(level(source), place.origin(), Hill.REACH));
        if (town.isEmpty()) {
            return said(source, "the castle is not loaded");
        }
        Raisers.town(town.get()).raise(level(source), Integer.MAX_VALUE);
        Cellars.stock(level(source), town.get());
        return said(source, "the castle is as new");
    }

    public static String where(MinecraftServer server) {
        Castle castle = Castle.of(server);
        return "castle " + castle.place().map(town -> town.origin().toShortString() + " looks " + town.front()).orElse("nowhere") + " " + castle.stands() + " shard " + castle.shard() + " fate " + castle.fate() + castle.standing().map(town -> ", shutters " + House.all().stream().flatMap(house -> house.shutters(town).stream()).filter(at -> server.overworld().isLoaded(at) && server.overworld().getBlockState(at).is(Blocks.SPRUCE_TRAPDOOR)).count() + " of " + House.all().stream().mapToInt(house -> house.shutters(town).size()).sum()).orElse("");
    }

    public static void forget() {
        Ashes.forget();
        Court.forget();
        Nights.forget();
        Raisers.forget();
        Scouts.forget();
        Vigil.forget();
    }
}
