package io.github.roman16.wayfarer.village;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import io.github.roman16.wayfarer.village.Village.Size;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.Donkey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Merchant {
    private static final String FOUND = "merchant.found";
    private static final String MET = "merchant.met";
    private static final int ASTRAY = 44;
    private static final int ASTRAY_CHUNKS = 4;
    private static final int BACK_BLOCKS = 9;
    private static final int GREETS_BLOCKS = 7;
    private static final int LOOK_BLOCKS = 96;
    private static final int WANDERS = 5;

    private Merchant() {}

    private static boolean waits(Village village) {
        return village.size() == Size.WALL && village.helps() && village.roadMade();
    }

    private static Optional<Person> find(ServerLevel level, BlockPos at) {
        return level.getEntitiesOfClass(Person.class, new AABB(at).inflate(LOOK_BLOCKS), person -> person.isAlive() && person.who() == Who.MERCHANT).stream().findFirst();
    }

    private static List<Donkey> donkeys(ServerLevel level, Village village, BlockPos at) {
        return level.getEntitiesOfClass(Donkey.class, new AABB(at).inflate(LOOK_BLOCKS), donkey -> donkey.isAlive() && donkey.getUUID().equals(village.donkey()));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Village village = Village.of(server);
        if (server.getTickCount() % Rounds.CHECK_TICKS != 0 || village.standing().isEmpty() || !waits(village)) {
            return;
        }
        ServerLevel level = server.overworld();
        Frame frame = village.standing().get();
        BlockPos road = Plan.road(frame);
        if (!Land.loaded(level, road, Plan.ROAD_REACH)) {
            return;
        }
        Frame cart = village.cart();
        if (!level.getBlockState(cart.at(1, 2, -2)).is(Blocks.SPRUCE_FENCE)) {
            Plan.cart(cart).raise(level, Integer.MAX_VALUE);
        }
        if (!Rounds.awake(level, cart.origin(), ASTRAY_CHUNKS)) {
            return;
        }
        Person merchant = find(level, cart.origin()).orElseGet(() -> {
            BlockPos at = Rounds.ground(level, cart.at(3, 0, 3));
            return Works.spawn(level, Things.PERSON.get(), Vec3.atBottomCenterOf(at), cart.front().toYRot(), person -> person.who(Who.MERCHANT));
        });
        Donkey donkey = donkeys(level, village, cart.origin()).stream().findFirst().orElseGet(() -> astray(level, village, cart));
        if (donkey.closerThan(merchant, BACK_BLOCKS)) {
            back(level, village, merchant, donkey);
        } else if (!Trip.of(server).said(MET) && level.getNearestPlayer(merchant, GREETS_BLOCKS) instanceof ServerPlayer player && !player.isSpectator() && !Talks.hears(player)) {
            greet(merchant, player);
        }
    }

    private static Donkey astray(ServerLevel level, Village village, Frame cart) {
        BlockPos at = Rounds.ground(level, cart.at(ASTRAY, 0, -6));
        Donkey donkey = Works.spawn(level, EntityType.DONKEY, Vec3.atBottomCenterOf(at), 0, animal -> {
            animal.setInvulnerable(true);
            animal.setPersistenceRequired();
            animal.setTamed(true);
            animal.restrictTo(at, WANDERS);
        });
        village.donkey(donkey.getUUID());
        return donkey;
    }

    private static void back(ServerLevel level, Village village, Person merchant, Donkey donkey) {
        if (Trip.of(level.getServer()).said(FOUND)) {
            return;
        }
        Trip.of(level.getServer()).say(FOUND);
        donkey.dropLeash(true, false);
        donkey.restrictTo(merchant.blockPosition(), WANDERS);
        level.playSound(null, donkey.blockPosition(), SoundEvents.DONKEY_EAT, SoundSource.NEUTRAL, 1, 1);
        Talks.stop(merchant);
        Talk talk = Talk.with(merchant).say(Voice.MERCHANT, "merchant.wayfarer.worried").say(Voice.MERCHANT, "merchant.wayfarer.tomorrow").then(() -> {
            village.helped(level.getDayTime());
            if (level.getNearestPlayer(merchant, LOOK_BLOCKS) instanceof ServerPlayer player) {
                give(player, new ItemStack(Items.SADDLE));
            }
        });
        Talks.start(talk.say(Voice.MERCHANT, "merchant.wayfarer.saddle"));
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5f, 1);
    }

    static void arrives(ServerLevel level, Village village, Frame frame) {
        Frame cart = village.cart();
        if (Land.loaded(level, Plan.road(frame), Plan.ROAD_REACH)) {
            Plan.uncarted(cart).raise(level, Integer.MAX_VALUE);
        }
        find(level, cart.origin()).ifPresent(Rounds::gone);
        donkeys(level, village, cart.origin()).forEach(donkey -> {
            BlockPos at = Plan.stall(frame).relative(frame.back(), 5);
            donkey.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            donkey.restrictTo(at, WANDERS);
        });
    }

    public static void greet(Person person, ServerPlayer player) {
        if (Talks.about(person)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        Trip trip = Trip.of(player.server);
        Village village = Village.of(player.server);
        Talk talk = Talk.with(person);
        if (village.burned()) {
            talk.say(Voice.MERCHANT, "merchant.wayfarer.burned");
        } else if (village.size().ordinal() >= Size.MARKET.ordinal()) {
            talk.say(Voice.MERCHANT, "merchant.wayfarer.market." + level.getDayTime() / Level.TICKS_PER_DAY % 2);
        } else if (village.builds()) {
            talk.say(Voice.MERCHANT, "merchant.wayfarer.leaves");
        } else if (trip.said(MET)) {
            talk.say(Voice.MERCHANT, "merchant.wayfarer.carrots");
        } else {
            trip.say(MET);
            talk.say(Voice.MERCHANT, "merchant.wayfarer.mud").say(Voice.MERCHANT, "merchant.wayfarer.left");
            asks(trip, talk, player);
        }
        Talks.start(talk);
    }

    private static void asks(Trip trip, Talk talk, ServerPlayer player) {
        Answer where = new Answer("merchant.wayfarer.ask.where", () -> talk.say(Voice.MERCHANT, "merchant.wayfarer.over_there").then(() -> {
            if (player.isAlive()) {
                give(player, new ItemStack(Items.LEAD));
            }
        }));
        if (trip.said("merchant.pushed")) {
            talk.ask(where);
            return;
        }
        talk.ask(where, new Answer("merchant.wayfarer.ask.push", () -> {
            trip.say("merchant.pushed");
            asks(trip, talk.say(Voice.MERCHANT, "merchant.wayfarer.deeper"), player);
        }));
    }
}
