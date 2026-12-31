package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Company;
import io.github.roman16.wayfarer.trip.Shards;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Singers {
    private static final int CHECK_TICKS = 10;
    private static final int NEAR_BED_BLOCKS = 40;
    private static final int SCENE_BLOCKS = 72;
    private static final int SINGS_FROM = 12600;
    private static final int SINGS_UNTIL = 13800;
    private static final int VERSES = 4;
    private static final int WHISPER_BLOCKS = 4;
    private static long sang = -1;

    private Singers() {}

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Desert desert = Desert.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || desert.camp().isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        BlockPos camp = desert.camp().get();
        if (!level.areEntitiesLoaded(ChunkPos.asLong(camp)) || !Song.anyoneNear(level, camp)) {
            return;
        }
        Trip trip = Trip.of(server);
        Camp.singer(level, camp, Person.Who.GIRL).filter(girl -> !trip.said("girl") && desert.bed().isEmpty()).ifPresent(girl -> {
            if (level.getNearestPlayer(girl, WHISPER_BLOCKS) instanceof ServerPlayer player && !player.isSpectator()) {
                greet(girl, player);
            }
        });
        Camp.singer(level, camp, Person.Who.OLD_SINGER).ifPresent(old -> {
            Player visitor = level.getNearestPlayer(old, Balance.get().talk().startBlocks());
            if (visitor instanceof ServerPlayer player && !player.isSpectator() && !trip.said("singers") && desert.bed().isEmpty()) {
                greet(old, player);
            }
            long time = level.getDayTime() % Level.TICKS_PER_DAY;
            long day = level.getDayTime() / Level.TICKS_PER_DAY;
            if (time > SINGS_FROM && time < SINGS_UNTIL && sang != day && !Talks.about(old) && trip.said("singers")) {
                sang = day;
                evening(level, desert, old);
            }
        });
    }

    private static void evening(ServerLevel level, Desert desert, Person old) {
        boolean sleeps = desert.bed().isPresent();
        Talk talk = Talk.with(old).reach(NEAR_BED_BLOCKS);
        for (int verse = 0; verse < VERSES; verse++) {
            int sung = verse;
            talk.then(() -> Song.sing(level, old.blockPosition(), sung, sleeps)).say(sleeps ? Voice.GIRL : Voice.OLD_SINGER, (sleeps ? "song.wayfarer.lullaby." : "song.wayfarer.old.") + (verse + 1));
        }
        if (!sleeps) {
            talk.then(() -> level.playSound(null, desert.beam().orElse(old.blockPosition()), Things.WORM_CRIES.get(), SoundSource.HOSTILE, 12, 1));
        }
        Talks.start(talk);
    }

    public static void greet(Person person, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (Talks.about(person) || Song.anyoneNear(level, person.blockPosition()) && Talks.hears(player)) {
            return;
        }
        Desert desert = Desert.of(player.server);
        Talk talk = Talk.with(person);
        switch (person.who()) {
            case DRUMMER -> talk.say(Voice.DRUMMER, desert.bed().isPresent() ? "drummer.wayfarer.hammer" : "drummer.wayfarer.sand");
            case FATHER -> Father.speak(level, desert, talk);
            case GIRL -> girl(level, desert, talk);
            case OLD_SINGER -> old(level, desert, talk, player);
            case SINGER -> talk.say(Voice.SINGER, desert.bed().isPresent() ? "singer.wayfarer.water" : "singer.wayfarer.stay");
            default -> {}
        }
        Talks.start(talk);
    }

    private static void old(ServerLevel level, Desert desert, Talk talk, ServerPlayer player) {
        Trip trip = Trip.of(level.getServer());
        if (desert.bed().isPresent()) {
            talk.say(Voice.OLD_SINGER, "old_singer.wayfarer.garden");
            return;
        }
        if (!trip.said("singers")) {
            trip.say("singers");
            talk.say(Voice.OLD_SINGER, trip.said("worm.threw") ? "old_singer.wayfarer.run" : "old_singer.wayfarer.whole").say(Voice.OLD_SINGER, "old_singer.wayfarer.rule");
        } else {
            talk.say(Voice.OLD_SINGER, desert.done() ? "old_singer.wayfarer.left" : "old_singer.wayfarer.softly");
        }
        if (!desert.done()) {
            ask(desert, talk, player, trip);
        }
    }

    private static void ask(Desert desert, Talk talk, ServerPlayer player, Trip trip) {
        List<Answer> answers = new ArrayList<>();
        if (!trip.said("singers.what")) {
            answers.add(new Answer("old_singer.wayfarer.ask.what", () -> {
                trip.say("singers.what");
                ask(desert, talk.say(Voice.OLD_SINGER, "old_singer.wayfarer.carries").say(Voice.OLD_SINGER, "old_singer.wayfarer.behind"), player, trip);
            }));
        }
        if (!trip.said("singers.drum")) {
            answers.add(new Answer("old_singer.wayfarer.ask.cross", () -> {
                trip.say("singers.drum");
                give(talk, player);
                ask(desert, talk, player, trip);
            }));
        }
        if (desert.shardSeen()) {
            answers.add(new Answer("old_singer.wayfarer.ask.keep", () -> talk.say(Voice.OLD_SINGER, "old_singer.wayfarer.keep").then(() -> Shards.leave(player.server, desert))));
        } else if (!trip.said("singers.light")) {
            answers.add(new Answer("old_singer.wayfarer.ask.light", () -> {
                trip.say("singers.light");
                ask(desert, talk.say(Voice.OLD_SINGER, "old_singer.wayfarer.holy").say(Voice.OLD_SINGER, "old_singer.wayfarer.dies"), player, trip);
            }));
        }
        answers.add(new Answer("old_singer.wayfarer.ask.go", () -> talk.say(Voice.OLD_SINGER, "old_singer.wayfarer.go")));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private static void give(Talk talk, ServerPlayer player) {
        talk.say(Voice.OLD_SINGER, "old_singer.wayfarer.drum").then(() -> Optional.ofNullable(player.server.getPlayerList().getPlayer(player.getUUID())).ifPresent(taker -> {
            ItemStack drum = new ItemStack(Things.DRUM.get());
            if (!taker.getInventory().add(drum)) {
                taker.drop(drum, false);
            }
            taker.level().playSound(null, taker.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 1);
        })).say(Voice.OLD_SINGER, "old_singer.wayfarer.beats");
    }

    private static void girl(ServerLevel level, Desert desert, Talk talk) {
        Trip trip = Trip.of(level.getServer());
        if (desert.bed().isPresent()) {
            talk.say(Voice.GIRL, "girl.wayfarer.after");
            return;
        }
        if (desert.fatherKnown() && !trip.said("girl.father")) {
            talk.ask(new Answer("girl.wayfarer.ask.alive", () -> {
                trip.say("girl.father");
                talk.say(Voice.GIRL, "girl.wayfarer.knew");
                if (desert.shard() == Region.Shard.LEFT) {
                    talk.say(Voice.GIRL, "girl.wayfarer.alone");
                }
            }));
            return;
        }
        if (desert.shard() == Region.Shard.LEFT) {
            talk.say(Voice.GIRL, "girl.wayfarer.alone");
            return;
        }
        if (trip.said("girl")) {
            talk.say(Voice.GIRL, "girl.wayfarer.listen");
            return;
        }
        trip.say("girl");
        talk.say(Voice.GIRL, "girl.wayfarer.back").say(Voice.GIRL, "girl.wayfarer.crying").ask(
                new Answer("girl.wayfarer.ask.why", () -> talk.say(Voice.GIRL, "girl.wayfarer.sleeps").say(Voice.GIRL, "girl.wayfarer.father").say(Voice.GIRL, "girl.wayfarer.still")),
                new Answer("girl.wayfarer.ask.sand", () -> talk.say(Voice.GIRL, "girl.wayfarer.quiet").say(Voice.GIRL, "girl.wayfarer.father").say(Voice.GIRL, "girl.wayfarer.still")));
    }

    public static boolean moment(MinecraftServer server) {
        Desert desert = Desert.of(server);
        return desert.bed().isPresent() && !Trip.of(server).said("singers.after")
                && server.overworld().players().stream().anyMatch(player -> player.position().closerThan(Vec3.atCenterOf(desert.bed().get().at()), SCENE_BLOCKS));
    }

    static void wake(ServerLevel level, Desert desert, Person old) {
        Trip trip = Trip.of(level.getServer());
        if (trip.said("singers.after") || Talks.about(old) || Talks.about(Voice.WAYFARER) || !trip.said(Company.gift(desert))) {
            return;
        }
        Talk talk = Talk.with(old).reach(SCENE_BLOCKS);
        talk.say(Voice.OLD_SINGER, "after.wayfarer.quiet").say(Voice.SINGER, "after.wayfarer.never").say(Voice.OLD_SINGER, "after.wayfarer.done")
                .then(() -> level.playSound(null, desert.bed().orElseThrow().at(), Things.WORM_SLEEPS.get(), SoundSource.HOSTILE, 6, 1)).say(Voice.NARRATOR, "after.wayfarer.breathes")
                .say(Voice.GIRL, "after.wayfarer.listen").say(Voice.FATHER, "after.wayfarer.first").then(() -> Song.sing(level, old.blockPosition(), 0, true)).say(Voice.GIRL, "song.wayfarer.lullaby.1")
                .then(() -> Song.sing(level, old.blockPosition(), 1, true)).say(Voice.GIRL, "song.wayfarer.lullaby.2").then(() -> trip.say("singers.after"))
                .say(Voice.OLD_SINGER, "after.wayfarer.stay").say(Voice.GIRL, "after.wayfarer.house").ask(
                        new Answer("after.wayfarer.ask.floor", () -> talk.say(Voice.GIRL, "after.wayfarer.floor")),
                        new Answer("after.wayfarer.ask.small", () -> talk.say(Voice.OLD_SINGER, "after.wayfarer.small")),
                        new Answer("after.wayfarer.ask.hammer", () -> talk.say(Voice.FATHER, "after.wayfarer.hammer")));
        Talks.start(talk);
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        sang = -1;
    }
}
