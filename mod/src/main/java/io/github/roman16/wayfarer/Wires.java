package io.github.roman16.wayfarer;

import io.github.roman16.wayfarer.client.BeamLights;
import io.github.roman16.wayfarer.client.CrowdMood;
import io.github.roman16.wayfarer.client.Darkness;
import io.github.roman16.wayfarer.client.Flying;
import io.github.roman16.wayfarer.client.ListPages;
import io.github.roman16.wayfarer.client.Movers;
import io.github.roman16.wayfarer.client.PagesScreen;
import io.github.roman16.wayfarer.client.Subtitles;
import io.github.roman16.wayfarer.client.Trembling;
import io.github.roman16.wayfarer.coast.Coast;
import io.github.roman16.wayfarer.desert.Desert;
import io.github.roman16.wayfarer.desert.Wound;
import io.github.roman16.wayfarer.end.Epilogue;
import io.github.roman16.wayfarer.end.Recaps;
import io.github.roman16.wayfarer.gift.Flight;
import io.github.roman16.wayfarer.gift.Motions;
import io.github.roman16.wayfarer.jungle.Crowd;
import io.github.roman16.wayfarer.jungle.Jungle;
import io.github.roman16.wayfarer.mountain.Mountains;
import io.github.roman16.wayfarer.snow.Snow;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.trip.Beams;
import io.github.roman16.wayfarer.trip.CountingListItem;
import io.github.roman16.wayfarer.trip.Dark;
import io.github.roman16.wayfarer.trip.Holes;
import io.github.roman16.wayfarer.walk.DragonMaskItem;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

final class Wires {
    private static final String VERSION = "1";

    private Wires() {}

    static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar wires = event.registrar(VERSION);
        wires.playToClient(Beams.Shown.TYPE, Beams.Shown.STREAM_CODEC, (shown, context) -> BeamLights.show(shown.beams()));
        wires.playToClient(Dark.TYPE, Dark.STREAM_CODEC, (dark, context) -> Darkness.fall(dark.ticks(), dark.elsewhere()));
        wires.playToClient(Coast.Seen.TYPE, Coast.Seen.STREAM_CODEC, (seen, context) -> Coast.know(seen));
        wires.playToClient(Desert.Seen.TYPE, Desert.Seen.STREAM_CODEC, (seen, context) -> Desert.know(seen));
        wires.playToClient(Flight.Lights.TYPE, Flight.Lights.STREAM_CODEC, (shown, context) -> Flying.show(shown.places()));
        wires.playToClient(Forest.Seen.TYPE, Forest.Seen.STREAM_CODEC, (seen, context) -> Forest.know(seen));
        wires.playToClient(CountingListItem.Opened.TYPE, CountingListItem.Opened.STREAM_CODEC, (opened, context) -> ListPages.open(opened.pages()));
        wires.playToClient(Crowd.Feels.TYPE, Crowd.Feels.STREAM_CODEC, (feels, context) -> CrowdMood.feel(feels.mood(), feels.ticks()));
        wires.playToClient(Jungle.Seen.TYPE, Jungle.Seen.STREAM_CODEC, (seen, context) -> Jungle.know(seen));
        wires.playToClient(Motions.Shown.TYPE, Motions.Shown.STREAM_CODEC, (shown, context) -> Movers.show(shown));
        wires.playToClient(Mountains.Seen.TYPE, Mountains.Seen.STREAM_CODEC, (seen, context) -> Mountains.know(seen));
        wires.playToClient(Holes.Seen.TYPE, Holes.Seen.STREAM_CODEC, (seen, context) -> Holes.know(seen.middles()));
        wires.playToClient(Snow.Seen.TYPE, Snow.Seen.STREAM_CODEC, (seen, context) -> Snow.know(seen));
        wires.playToClient(Epilogue.Told.TYPE, Epilogue.Told.STREAM_CODEC, (told, context) -> PagesScreen.ends(told.pages()));
        wires.playToClient(Recaps.Missed.TYPE, Recaps.Missed.STREAM_CODEC, (missed, context) -> PagesScreen.recaps(missed.pages()));
        wires.playToClient(Talks.Heard.TYPE, Talks.Heard.STREAM_CODEC, (heard, context) -> Subtitles.hear(heard));
        wires.playToClient(Talks.Offered.TYPE, Talks.Offered.STREAM_CODEC, (offered, context) -> Subtitles.offer(offered.answers()));
        wires.playToClient(Wound.Shake.TYPE, Wound.Shake.STREAM_CODEC, (shake, context) -> Trembling.shake(shake.strength(), shake.ticks()));
        wires.playToServer(DragonMaskItem.Roar.TYPE, DragonMaskItem.Roar.STREAM_CODEC, DragonMaskItem::roar);
        wires.playToServer(Epilogue.Read.TYPE, Epilogue.Read.STREAM_CODEC, Epilogue::read);
        wires.playToServer(Flight.Roars.TYPE, Flight.Roars.STREAM_CODEC, Flight::roars);
        wires.playToServer(Motions.Moves.TYPE, Motions.Moves.STREAM_CODEC, Motions::heard);
        wires.playToServer(Talks.Pick.TYPE, Talks.Pick.STREAM_CODEC, Talks::picked);
    }
}
