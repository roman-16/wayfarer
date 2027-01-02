package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.people.Acquaintances;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.Arrays;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;

public final class Reminders {
    private static final int LINES = 4;
    private static final String REMINDED = "reminded.";

    private Reminders() {}

    public static void greets(Talk talk, Entity about) {
        if (!(about instanceof Person person) || about.getServer() == null || Ending.of(about.getServer()).fate() != Ending.Fate.SEES) {
            return;
        }
        MinecraftServer server = about.getServer();
        Trip trip = Trip.of(server);
        String who = person.who().id();
        if (trip.said(REMINDED + who) || !Acquaintances.of(server).met().containsKey(who)) {
            return;
        }
        Arrays.stream(Voice.values()).filter(voice -> voice.name().equals(person.who().name())).findFirst().ifPresent(voice -> {
            trip.say(REMINDED + who);
            talk.say(voice, "reminds.wayfarer." + Math.floorMod(who.hashCode(), LINES));
        });
    }
}
