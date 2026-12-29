package io.github.roman16.wayfarer;

import io.github.roman16.wayfarer.client.BeamLights;
import io.github.roman16.wayfarer.client.Subtitles;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.trip.Beams;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

final class Wires {
    private static final String VERSION = "1";

    private Wires() {}

    static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar wires = event.registrar(VERSION);
        wires.playToClient(Beams.Shown.TYPE, Beams.Shown.STREAM_CODEC, (shown, context) -> BeamLights.show(shown.beams()));
        wires.playToClient(Forest.Seen.TYPE, Forest.Seen.STREAM_CODEC, (seen, context) -> Forest.know(seen));
        wires.playToClient(Talks.Heard.TYPE, Talks.Heard.STREAM_CODEC, (heard, context) -> Subtitles.hear(heard));
        wires.playToClient(Talks.Offered.TYPE, Talks.Offered.STREAM_CODEC, (offered, context) -> Subtitles.offer(offered.answers()));
        wires.playToServer(Talks.Pick.TYPE, Talks.Pick.STREAM_CODEC, Talks::picked);
    }
}
