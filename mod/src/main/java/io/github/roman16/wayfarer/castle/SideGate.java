package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Castle.Fate;
import io.github.roman16.wayfarer.jungle.Jungle;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.people.Rounds.Spot;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class SideGate {
    private static final String LINE = "captain.wayfarer.castle.";
    private static final String OPEN = "castle.side_gate";

    private SideGate() {}

    private static boolean waits(ServerLevel level, Castle castle, Frame town) {
        long now = level.getDayTime();
        return Jungle.of(level.getServer()).freedCaptain() && castle.risen(now) && !Courtiers.asleep(level, town);
    }

    private static Spot spot(Frame town) {
        return Spot.standing(Keep.sideDoor(town).relative(town.left(), 2).relative(town.front()), town.left());
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Castle castle = Castle.of(server);
        if (server.getTickCount() % Rounds.CHECK_TICKS != 0 || castle.lived().isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Frame town = castle.lived().get();
        if (waits(level, castle, town)) {
            Spot spot = spot(town);
            Rounds.walk(level, Rounds.only(level, Courtiers.all(level, town, Who.CAPTAIN), spot, Who.CAPTAIN), spot, from -> spot.at(), 1);
        }
    }

    public static boolean greets(Person captain, ServerPlayer player) {
        Castle castle = Castle.of(player.server);
        if (castle.standing().filter(town -> captain.position().closerThan(Vec3.atCenterOf(town.origin()), Hill.REACH)).isEmpty()) {
            return false;
        }
        if (Talks.about(captain)) {
            return true;
        }
        Trip trip = Trip.of(player.server);
        Talk talk = Talk.with(captain);
        if (castle.fate() == Fate.SPARED) {
            talk.say(Voice.CAPTAIN, LINE + "spared").say(Voice.CAPTAIN, LINE + "spared.more");
        } else if (trip.said(OPEN)) {
            talk.say(Voice.CAPTAIN, LINE + "again");
        } else {
            talk.say(Voice.CAPTAIN, LINE + "one");
            Jungle.of(player.server).given().ifPresent(given -> talk.say(Voice.CAPTAIN, LINE + "won").say(Voice.CAPTAIN, LINE + "yours").then(() -> returns(player, given)));
            talk.say(Voice.CAPTAIN, LINE + "door").then(() -> opens(player.serverLevel(), castle, trip)).say(Voice.CAPTAIN, LINE + "kitchen");
        }
        Talks.start(talk);
        return true;
    }

    private static void returns(ServerPlayer talked, CompoundTag given) {
        Jungle jungle = Jungle.of(talked.server);
        if (jungle.given().isEmpty()) {
            return;
        }
        jungle.returned();
        ServerPlayer player = Optional.ofNullable(talked.server.getPlayerList().getPlayer(given.getUUID("owner"))).filter(owner -> owner.isAlive() && owner.distanceTo(talked) < Hill.RINGS[0]).orElse(talked);
        if (given.contains("item")) {
            ItemStack.parse(player.registryAccess(), given.getCompound("item")).ifPresent(thing -> {
                if (!player.getInventory().add(thing)) {
                    player.drop(thing, false);
                }
            });
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 0.8f);
        } else if (given.contains("horse")) {
            CompoundTag horse = given.getCompound("horse");
            horse.remove("UUID");
            Entity back = EntityType.loadEntityRecursive(horse, player.serverLevel(), loaded -> loaded);
            if (back != null) {
                back.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
                player.serverLevel().addFreshEntity(back);
            }
        }
    }

    static void opens(ServerLevel level, Castle castle, Trip trip) {
        trip.say(OPEN);
        castle.standing().ifPresent(town -> {
            BlockPos door = Keep.sideDoor(town);
            for (BlockPos half : List.of(door, door.above())) {
                BlockState state = level.getBlockState(half);
                if (state.is(Blocks.IRON_DOOR)) {
                    level.setBlockAndUpdate(half, state.setValue(DoorBlock.OPEN, true));
                }
            }
            level.playSound(null, door, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1, 0.9f);
        });
    }
}
