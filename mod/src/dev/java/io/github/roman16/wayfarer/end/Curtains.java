package io.github.roman16.wayfarer.end;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.roman16.wayfarer.burned.BurnedTown;
import io.github.roman16.wayfarer.castle.Heralds;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.gift.Flight;
import io.github.roman16.wayfarer.region.LateRegion;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.trip.Beams;
import io.github.roman16.wayfarer.trip.Company;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

public final class Curtains {
    private static final int AFTER = 7;
    private static final int EVENING = 13400;
    private static final int POND = 5;

    private Curtains() {}

    public static LiteralArgumentBuilder<CommandSourceStack> into(LiteralArgumentBuilder<CommandSourceStack> end) {
        end.executes(context -> {
            finishes(context.getSource().getServer(), 0);
            night(context.getSource().getServer());
            return said(context.getSource(), "all eight shards are taken and it is evening: light a fire, or look for a still lake");
        });
        end.then(Commands.literal("left").then(Commands.argument("shards", IntegerArgumentType.integer(0, 8)).executes(context -> {
            finishes(context.getSource().getServer(), IntegerArgumentType.getInteger(context, "shards"));
            return said(context.getSource(), "so many shards are left behind, the others taken");
        })));
        end.then(Commands.literal("fire").executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            finishes(player.server, 0);
            night(player.server);
            return said(context.getSource(), "the last evening begins at the fire " + fire(player).toShortString());
        }));
        end.then(Commands.literal("lake").executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            finishes(player.server, 0);
            night(player.server);
            return said(context.getSource(), "a still pond lies ahead at " + pond(player).toShortString());
        }));
        end.then(Commands.literal("fight").executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            finishes(player.server, 0);
            night(player.server);
            Ending.of(player.server).rise();
            LastFight.begins(player.serverLevel(), fire(player));
            return said(context.getSource(), "the dragon waits in the nearest wood");
        }));
        end.then(Commands.literal("dragon").executes(context -> said(context.getSource(), Optional.ofNullable(LastFight.dragon()).map(dragon -> dragon.stance() + " with " + (int) dragon.getHealth() + " at " + dragon.blockPosition().toShortString()).orElse("no dragon fights"))));
        end.then(Commands.literal("wood").executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            return Optional.ofNullable(LastFight.dragon()).map(dragon -> {
                player.serverLevel().getChunkAt(LastFight.wood());
                BlockPos at = Land.ground(player.serverLevel(), LastFight.wood().getX(), LastFight.wood().getZ()).above();
                player.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
                return said(context.getSource(), "the wood " + at.toShortString() + ", the dragon " + dragon.stance() + " at " + dragon.blockPosition().toShortString() + " with " + (int) dragon.getHealth() + " of " + (int) dragon.getMaxHealth());
            }).orElseGet(() -> said(context.getSource(), "end failed: the wood is still looked for, or nobody drew a sword"));
        }));
        for (Ending.Fate fate : List.of(Ending.Fate.EYES, Ending.Fate.KILLED, Ending.Fate.SEES)) {
            end.then(Commands.literal(fate.name().toLowerCase(Locale.ROOT)).executes(context -> {
                ServerPlayer player = context.getSource().getPlayerOrException();
                finishes(player.server, 0);
                night(player.server);
                Epilogue.begins(player.serverLevel(), fate, fire(player));
                return said(context.getSource(), "this is how it ends: " + fate);
            }));
        }
        end.then(Commands.literal("visit").executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            night(player.server);
            Visits.comes(player.serverLevel(), fire(player));
            return said(context.getSource(), "it comes to the fire");
        }));
        end.then(Commands.literal("where").executes(context -> {
            Ending ending = Ending.of(context.getSource().getServer());
            return said(context.getSource(), "fate " + ending.fate() + ", risen " + ending.risen() + ", missing " + ending.holes().stream().map(BlockPos::toShortString).toList() + ", grave " + ending.grave().map(BlockPos::toShortString).orElse("none"));
        }));
        return end;
    }

    static void finishes(MinecraftServer server, int left) {
        long now = server.overworld().getDayTime();
        Trip trip = Trip.of(server);
        trip.say(Company.FIRST);
        trip.say(Flight.REFUSED);
        Truth.of(server).know();
        List<Region> regions = Regions.all(server);
        for (Region region : regions) {
            if (region instanceof LateRegion late) {
                late.rise(AFTER, 0);
            }
            if (!region.done() && regions.indexOf(region) < left) {
                region.leave(now);
            } else if (!region.done()) {
                region.take();
                region.give();
            }
            trip.say(Company.gift(region));
        }
        Heralds.spares(server);
        BurnedTown.of(server).tell(BurnedTown.Houses.TWENTY, now);
        BurnedTown.of(server).limits();
        Beams.show(server);
    }

    private static void night(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (!LastEvening.night(level)) {
            level.setDayTime(level.getDayTime() / Level.TICKS_PER_DAY * Level.TICKS_PER_DAY + EVENING + (level.getDayTime() % Level.TICKS_PER_DAY > EVENING ? Level.TICKS_PER_DAY : 0));
        }
    }

    static BlockPos fire(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos ahead = player.blockPosition().relative(player.getDirection(), 2);
        BlockPos fire = Land.ground(level, ahead.getX(), ahead.getZ()).above();
        level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        return fire;
    }

    static BlockPos pond(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos middle = player.blockPosition().relative(player.getDirection(), POND + 2).below();
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-POND - 1, -4, -POND - 1), middle.offset(POND + 1, 6, POND + 1))) {
            boolean rim = Math.max(Math.abs(at.getX() - middle.getX()), Math.abs(at.getZ() - middle.getZ())) > POND || at.getY() == middle.getY() - 4;
            level.setBlock(at, at.getY() > middle.getY() ? Blocks.AIR.defaultBlockState() : rim ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.WATER.defaultBlockState(), 2 | 16);
        }
        return middle.immutable();
    }

    public static void forget() {
        Epilogue.forget();
        GivenBack.forget();
        LastEvening.forget();
        LastFight.forget();
        Losses.forget();
        Recaps.forget();
        StillWater.forget();
        Visits.forget();
        Woods.forget();
    }

    private static int said(CommandSourceStack source, String line) {
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }
}
