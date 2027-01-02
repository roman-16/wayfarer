package io.github.roman16.wayfarer.trip;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.burned.Cinders;
import io.github.roman16.wayfarer.castle.Heralds;
import io.github.roman16.wayfarer.coast.Cliffs;
import io.github.roman16.wayfarer.desert.Inside;
import io.github.roman16.wayfarer.desert.Sands;
import io.github.roman16.wayfarer.dragon.PassingDragon;
import io.github.roman16.wayfarer.end.Curtains;
import io.github.roman16.wayfarer.jungle.Paths;
import io.github.roman16.wayfarer.mountain.Ridges;
import io.github.roman16.wayfarer.snow.Drifts;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.town.Town;
import io.github.roman16.wayfarer.village.Mayors;
import io.github.roman16.wayfarer.walk.DrownedKing;
import io.github.roman16.wayfarer.walk.LostHorse;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Jump {
    private static final int ABOVE = 100;
    private static final int AHEAD = 128;
    private static final int BEFORE = 36;
    private static final int[][] FLOOR_SPOTS = {{0, -15}, {12, 14}, {-14, -14}, {0, 9}, {0, 6}, {0, 8}};
    private static final int HUT_BEFORE = 14;
    private static final int LOADED = 64;
    private static final int OWNER = 2;
    private static final int WOLF_BEFORE = 14;

    private Jump() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        LiteralArgumentBuilder<CommandSourceStack> trip = Commands.literal("trip").requires(source -> source.hasPermission(OWNER));
        for (Trip.Kind kind : Trip.Kind.values()) {
            trip.then(Commands.literal(kind.name().toLowerCase(Locale.ROOT)).executes(context -> station(context.getSource(), context.getSource().getPlayerOrException(), kind)));
        }
        trip.then(Commands.literal("hut").executes(context -> hut(context.getSource(), context.getSource().getPlayerOrException())));
        trip.then(Commands.literal("coast").executes(context -> Cliffs.coast(context.getSource(), context.getSource().getPlayerOrException())));
        trip.then(Commands.literal("below").then(Commands.argument("blocks", IntegerArgumentType.integer(0, 120))
                .executes(context -> Cliffs.below(context.getSource(), context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "blocks")))));
        trip.then(Commands.literal("fall").executes(context -> Cliffs.fall(context.getSource(), context.getSource().getPlayerOrException())));
        trip.then(Commands.literal("house").then(Commands.argument("beds", IntegerArgumentType.integer(0, 3)).executes(context -> Cliffs.house(context.getSource(), IntegerArgumentType.getInteger(context, "beds")))));
        trip.then(Commands.literal("camp").executes(context -> Sands.camp(context.getSource(), context.getSource().getPlayerOrException())));
        trip.then(Commands.literal("desert").executes(context -> Sands.edge(context.getSource(), context.getSource().getPlayerOrException())));
        trip.then(Commands.literal("inside").then(Commands.argument("x", IntegerArgumentType.integer(0, Inside.LONG))
                .executes(context -> Sands.inside(context.getSource(), context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "x")))));
        trip.then(Mayors.into(Commands.literal("village")));
        trip.then(Cinders.into(Commands.literal("burned")));
        trip.then(Heralds.into(Commands.literal("castle")));
        trip.then(Curtains.into(Commands.literal("end")));
        trip.then(Commands.literal("oasis").then(Commands.argument("stage", IntegerArgumentType.integer(1, 4))
                .executes(context -> Sands.village(context.getSource(), context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "stage")))));
        trip.then(Commands.literal("wolf").executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            Vec3 at = player.position().add(player.getLookAngle().multiply(1, 0, 1).normalize().scale(WOLF_BEFORE));
            Works.spawn(player.serverLevel(), Things.OLD_WOLF.get(), Vec3.atBottomCenterOf(Land.ground(player.serverLevel(), (int) Math.floor(at.x), (int) Math.floor(at.z)).above()), player.getYRot() + 180, wolf -> wolf.hunt(player.server.getPlayerCount()));
            return said(context.getSource(), "the wolf stands before you");
        }));
        trip.then(Commands.literal("horse").executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            return said(context.getSource(), LostHorse.stand(player.serverLevel(), player, 24) ? "the horse stands ahead" : "trip failed: no ground in sight for the horse");
        }));
        trip.then(Commands.literal("rise").executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            BlockPos river = Trip.of(player.server).ford().orElseThrow();
            player.serverLevel().getEntitiesOfClass(DrownedKing.class, new AABB(river).inflate(LOADED)).forEach(DrownedKing::discard);
            DrownedKing.rise(player.serverLevel(), river);
            return said(context.getSource(), "the king rises at " + river.toShortString());
        }));
        trip.then(Commands.literal("temple").executes(context -> Paths.temple(context.getSource(), context.getSource().getPlayerOrException())));
        trip.then(Commands.literal("room").then(Commands.argument("room", IntegerArgumentType.integer(1, 5))
                .executes(context -> Paths.room(context.getSource(), context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "room")))));
        trip.then(Commands.literal("rebuild").executes(context -> Paths.again(context.getSource()))
                .then(Commands.literal("burned").executes(context -> Cinders.again(context.getSource())))
                .then(Commands.literal("castle").executes(context -> Heralds.again(context.getSource())))
                .then(Commands.literal("library").executes(context -> Ridges.again(context.getSource())))
                .then(Commands.literal("snow").executes(context -> Drifts.again(context.getSource())))
                .then(Commands.literal("village").executes(context -> Mayors.again(context.getSource()))));
        trip.then(Commands.literal("lake").executes(context -> Drifts.lake(context.getSource(), context.getSource().getPlayerOrException())));
        trip.then(Commands.literal("glen").executes(context -> Drifts.glen(context.getSource(), context.getSource().getPlayerOrException())));
        trip.then(Commands.literal("den").then(Commands.argument("den", IntegerArgumentType.integer(1, 5)).executes(context -> Drifts.den(context.getSource(), context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "den")))));
        trip.then(Commands.literal("library").executes(context -> Ridges.library(context.getSource(), context.getSource().getPlayerOrException()))
                .then(Commands.argument("x", IntegerArgumentType.integer()).then(Commands.argument("y", IntegerArgumentType.integer()).then(Commands.argument("z", IntegerArgumentType.integer())
                        .executes(context -> Ridges.inside(context.getSource(), context.getSource().getPlayerOrException(), new BlockPos(IntegerArgumentType.getInteger(context, "x"), IntegerArgumentType.getInteger(context, "y"), IntegerArgumentType.getInteger(context, "z"))))))));
        trip.then(Commands.literal("up").then(Commands.argument("blocks", IntegerArgumentType.integer(0)).executes(context -> Ridges.way(context.getSource(), context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "blocks")))));
        trip.then(Commands.literal("cave").then(Commands.argument("cave", IntegerArgumentType.integer(1, 2)).executes(context -> Ridges.cave(context.getSource(), context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "cave")))));
        trip.then(Commands.literal("spot").then(Commands.argument("room", IntegerArgumentType.integer(1, 4)).then(Commands.argument("x", IntegerArgumentType.integer()).then(Commands.argument("y", IntegerArgumentType.integer())
                .then(Commands.argument("z", IntegerArgumentType.integer()).executes(context -> Paths.spot(context.getSource(), context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "room"),
                        new BlockPos(IntegerArgumentType.getInteger(context, "x"), IntegerArgumentType.getInteger(context, "y"), IntegerArgumentType.getInteger(context, "z")))))))));
        trip.then(Commands.literal("worm").executes(context -> Sands.worm(context.getSource(), context.getSource().getPlayerOrException())));
        trip.then(Commands.literal("town").then(Commands.argument("floor", IntegerArgumentType.integer(1, Town.FLOORS))
                .executes(context -> town(context.getSource(), context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "floor")))));
        trip.then(Commands.literal("at").then(Commands.argument("x", IntegerArgumentType.integer()).then(Commands.argument("y", IntegerArgumentType.integer())
                .then(Commands.argument("z", IntegerArgumentType.integer()).executes(context -> at(context.getSource(), context.getSource().getPlayerOrException(),
                        new BlockPos(IntegerArgumentType.getInteger(context, "x"), IntegerArgumentType.getInteger(context, "y"), IntegerArgumentType.getInteger(context, "z"))))))));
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
            Forest forest = Forest.of(context.getSource().getServer());
            StringBuilder line = new StringBuilder("begin " + state.begin().toShortString() + ", evening " + state.evening() + ", hunt " + state.hunt() + ", town "
                    + forest.site().map(site -> site.middle().toShortString() + " gate " + site.gate()).orElse("nowhere") + ", entrance " + forest.head().filter(at -> forest.headRaised()).map(BlockPos::toShortString).orElse("not yet")
                    + ", shard " + forest.shard() + ", told " + forest.told());
            for (Trip.Kind kind : Trip.Kind.values()) {
                state.station(kind).ifPresent(station -> line.append(", ").append(kind).append(' ').append(station.at().toShortString()).append(station.raised() ? "" : " not yet"));
            }
            return said(context.getSource(), line.append(", ").append(Sands.where(context.getSource().getServer())).append(", ").append(Cliffs.where(context.getSource().getServer())).append(", ").append(Paths.where(context.getSource().getServer())).append(", ").append(Ridges.where(context.getSource().getServer())).append(", ").append(Drifts.where(context.getSource().getServer())).append(", ").append(Mayors.where(context.getSource().getServer())).append(", ").append(Cinders.where(context.getSource().getServer())).append(", ").append(Heralds.where(context.getSource().getServer())).toString());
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
        trip.station(kind).filter(station -> kind == Trip.Kind.HEALER && !station.raised()).ifPresent(station -> {
            load(level, station.at());
            Way.build(level, trip, kind, station);
        });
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
        Vec3 way = Vec3.atCenterOf(Beams.goal(player).orElse(player.blockPosition())).subtract(player.position()).multiply(1, 0, 1);
        Vec3 to = player.position().add(way.normalize().scale(Math.min(blocks, way.length())));
        level.getChunk(SectionPos.blockToSectionCoord(to.x), SectionPos.blockToSectionCoord(to.z));
        BlockPos feet = Land.ground(level, (int) Math.floor(to.x), (int) Math.floor(to.z)).above();
        player.teleportTo(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, player.getYRot(), player.getXRot());
        return said(source, Math.round(Math.max(0, way.length() - blocks)) + " blocks to go");
    }

    private static Optional<Town.Site> enter(CommandSourceStack source, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Forest forest = Forest.of(level.getServer());
        Town.Site site = forest.site().orElseThrow();
        while (!forest.headRaised() && Way.ready(level, Way.head(level, site)) && Way.ready(level, site.middle())) {
            Way.enter(level, site);
        }
        if (!forest.headRaised() || !Way.ready(level, site.middle())) {
            player.getAbilities().flying = player.isCreative();
            player.onUpdateAbilities();
            player.teleportTo(level, site.middle().getX(), site.middle().getY() + ABOVE, site.middle().getZ(), 0, 90);
            said(source, "the land around the town is still made, ask again");
            return Optional.empty();
        }
        return Optional.of(site);
    }

    private static int hut(CommandSourceStack source, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (enter(source, player).isEmpty()) {
            return 0;
        }
        Forest.Home home = Forest.of(level.getServer()).home().orElseThrow();
        BlockPos spot = home.at(2, 0, HUT_BEFORE);
        BlockPos feet = Land.ground(level, spot.getX(), spot.getZ()).above();
        player.teleportTo(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, home.facing().getOpposite().toYRot(), 0);
        return said(source, "the hut stands at " + home.middle().toShortString() + ", the entrance at " + Forest.of(level.getServer()).head().orElseThrow().toShortString());
    }

    private static int at(CommandSourceStack source, ServerPlayer player, BlockPos local) {
        ServerLevel level = player.serverLevel();
        Optional<Town.Site> site = enter(source, player);
        if (site.isEmpty()) {
            return 0;
        }
        BlockPos to = site.get().at(local.getX(), local.getY(), local.getZ());
        player.teleportTo(level, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, player.getYRot(), player.getXRot());
        return said(source, "at " + to.toShortString());
    }

    private static int town(CommandSourceStack source, ServerPlayer player, int floor) {
        int[] spot = FLOOR_SPOTS[floor - 1];
        return at(source, player, new BlockPos(spot[0], 1 - Town.PITCH * (floor - 1), spot[1]));
    }
}
