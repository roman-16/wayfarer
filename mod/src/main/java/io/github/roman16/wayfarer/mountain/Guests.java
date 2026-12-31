package io.github.roman16.wayfarer.mountain;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.trip.Embers;
import io.github.roman16.wayfarer.trip.Scenes;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Guests {
    private static final int CHECK_TICKS = 10;
    private static final int COMES_TICKS = 1200;
    private static final int GREETS_BLOCKS = 6;
    private static final int LOOK_BLOCKS = 24;
    private static final String TOGETHER = "guests.together";
    private static final String IN_CAVE = "deserter.cave";
    private static final String MET = "deserter.cave.met";
    private static final Set<Who> LONELY = EnumSet.of(Who.DESERTER, Who.OLD_WOMAN, Who.STRANGER);

    private Guests() {}

    private static boolean book(ItemStack stack) {
        return stack.is(Things.HER_BOOK.get());
    }

    static boolean carried(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().stream().anyMatch(player -> player.getInventory().contains(Guests::book));
    }

    static void lend(ServerPlayer player) {
        if (!player.getInventory().contains(Guests::book)) {
            ItemStack book = new ItemStack(Things.HER_BOOK.get());
            if (!player.getInventory().add(book)) {
                player.drop(book, false);
            }
            player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 1);
        }
    }

    static boolean news(Mountains mountains, Trip trip) {
        return mountains.guestHere() && !trip.said(TOGETHER);
    }

    private static Voice voice(Who who) {
        return Voice.valueOf(who.name());
    }

    private static Talk says(Talk talk, Who who, String line) {
        return talk.say(voice(who), who.id() + ".wayfarer.library." + line);
    }

    static void together(ServerLevel level, Mountains mountains, Trip trip, Talk talk) {
        Who who = mountains.guest().orElseThrow();
        trip.say(TOGETHER);
        Librarian.says(talk, "company." + who.id());
        says(talk, who, "first");
        Librarian.says(talk, "answers." + who.id());
        says(talk, who, "second");
        if (!mountains.taken()) {
            Librarian.says(talk, "stove");
        }
    }

    static void attend(ServerLevel level, Mountains mountains, Peak peak) {
        if (mountains.guest().isEmpty()) {
            return;
        }
        Who who = mountains.guest().get();
        boolean seen = level.getNearestPlayer(peak.base().getX(), peak.base().getY(), peak.base().getZ(), LOOK_BLOCKS, false) != null;
        if (!mountains.guestHere() && level.getGameTime() >= mountains.guestAt() + COMES_TICKS && !seen) {
            mountains.guestComes();
        }
        if (mountains.guestHere() && Librarian.find(level, peak, who).isEmpty()) {
            Librarian.sit(level, who, Library.otherChair(peak.frame()), peak);
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (server.getTickCount() % CHECK_TICKS == 0 && trip.said(Scenes.SAVED) && !trip.said(MET)) {
            Mountains mountains = Mountains.of(server);
            mountains.peak().filter(peak -> mountains.laid(Trail.part(peak, 0)) && server.overworld().isPositionEntityTicking(Trail.middle(peak, Trail.part(peak, 0)))).ifPresent(peak -> hide(server.overworld(), trip, peak));
        }
    }

    private static void hide(ServerLevel level, Trip trip, Peak peak) {
        Trail.Cave cave = Trail.cave(level, peak, 0);
        if (!level.isPositionEntityTicking(cave.middle())) {
            return;
        }
        if (trip.said(IN_CAVE)) {
            level.getEntitiesOfClass(Person.class, new AABB(cave.middle()).inflate(GREETS_BLOCKS), Guests::inCave).stream().filter(man -> !man.leaving() && !Talks.about(man)).findFirst().ifPresent(man -> {
                if (level.getNearestPlayer(man, GREETS_BLOCKS) instanceof ServerPlayer player && !player.isSpectator() && !Talks.hears(player) && man.hasLineOfSight(player)) {
                    cave(man, player);
                }
            });
        } else {
            trip.say(IN_CAVE);
            Works.spawn(level, Things.PERSON.get(), Trail.bed(cave), cave.mouth().toYRot(), person -> {
                person.who(Who.DESERTER);
                person.posture(Person.Posture.SITTING);
                person.addTag(IN_CAVE);
            });
        }
    }

    public static boolean inCave(Person person) {
        return person.getTags().contains(IN_CAVE);
    }

    public static boolean hosted(ServerLevel level, Person person) {
        Mountains mountains = Mountains.of(level.getServer());
        return mountains.guestHere() && mountains.guest().filter(person.who()::equals).isPresent() && mountains.peak().filter(peak -> person.blockPosition().closerThan(peak.base(), LOOK_BLOCKS)).isPresent();
    }

    public static boolean greets(Person person, ServerPlayer player) {
        Mountains mountains = Mountains.of(player.server);
        if (Talks.about(person)) {
            return false;
        }
        if (hosted(player.serverLevel(), person)) {
            Talks.start(says(Talk.with(person), person.who(), "later"));
            return true;
        }
        if (book(player.getMainHandItem()) && LONELY.contains(person.who()) && mountains.guest().isEmpty() && hands(person, player)) {
            return true;
        }
        if (person.who() == Who.DESERTER && inCave(person)) {
            cave(person, player);
            return true;
        }
        return false;
    }

    private static void cave(Person man, ServerPlayer player) {
        Trip trip = Trip.of(player.server);
        Talk talk = Talk.with(man);
        if (trip.said(MET)) {
            says(talk, Who.DESERTER, "again");
        } else {
            trip.say(MET);
            says(says(says(says(talk, Who.DESERTER, "you"), Who.DESERTER, "horses"), Who.DESERTER, "day"), Who.DESERTER, "wool");
        }
        Talks.start(talk);
    }

    private static boolean hands(Person person, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Trip trip = Trip.of(player.server);
        Forest forest = Forest.of(player.server);
        Talk talk = Talk.with(person);
        switch (person.who()) {
            case DESERTER -> {
                if (!inCave(person)) {
                    return false;
                }
            }
            case OLD_WOMAN -> {
                if (forest.shard() != Region.Shard.TAKEN || forest.told() == Forest.Told.NOTHING) {
                    Talks.start(says(talk, Who.OLD_WOMAN, "lamp"));
                    return true;
                }
                if (forest.told() == Forest.Told.LIE) {
                    says(talk, Who.OLD_WOMAN, "coming");
                }
            }
            case STRANGER -> {
                if (!Embers.his(level, person) || !trip.said("stranger.met") || person.leaving()) {
                    return false;
                }
            }
            default -> {
                return false;
            }
        }
        UUID giver = player.getUUID();
        says(says(talk, person.who(), "leafs"), person.who(), "whose").ask(
                new Answer("guest.wayfarer.ask.hers", () -> says(says(talk, person.who(), "reads"), person.who(), "goes").then(() -> goes(level, person, giver))),
                new Answer("guest.wayfarer.ask.mine", () -> says(talk, person.who(), "back")));
        Talks.start(talk);
        return true;
    }

    private static void goes(ServerLevel level, Person person, UUID giver) {
        Mountains mountains = Mountains.of(level.getServer());
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(giver);
        if (mountains.guest().isPresent() || player == null) {
            return;
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (book(player.getInventory().getItem(slot))) {
                player.getInventory().setItem(slot, ItemStack.EMPTY);
                break;
            }
        }
        mountains.invite(person.who(), level.getGameTime());
        person.setNoGravity(false);
        Vec3 to = mountains.peak().map(peak -> Vec3.atCenterOf(peak.base()).subtract(person.position())).orElse(person.getLookAngle());
        person.leave(to, false);
    }

    @SubscribeEvent
    static void loses(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity() instanceof Person person && event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && LONELY.contains(person.who())) {
            Mountains mountains = Mountains.of(level.getServer());
            boolean elsewhere = mountains.peak().filter(peak -> person.blockPosition().closerThan(peak.base(), LOOK_BLOCKS)).isEmpty();
            if (mountains.guest().filter(person.who()::equals).isPresent() && elsewhere) {
                event.setCanceled(true);
            }
        }
    }
}
