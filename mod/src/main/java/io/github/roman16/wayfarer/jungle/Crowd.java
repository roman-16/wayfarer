package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Masons;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Crowd {
    static final int NEAR_BLOCKS = 112;
    private static final double LEANS = 0.25;
    private static final int CALM_BLOCKS = 64;
    private static final int CHECK_TICKS = 20;
    private static final int EMPTY = 3;
    private static final int FULL = 80;
    private static final int HEARD_FROM = 7;
    private static final int LOWEST = 17;
    private static final int COME_A_TIME = 16;
    private static final int HIGHEST = 9;
    private static final int LOOKS_BLOCKS = 40;
    private static final int SEEN_BLOCKS = 10;
    private static final int STANDS = 6;

    private static List<Seat> seats;
    private static Grounds seated;

    private Crowd() {}

    public enum Mood {
        CALM(0),
        CHEERS(80),
        LAUGHS(60),
        SINGS(100),
        WHISTLES(50);

        private final int ticks;

        Mood(int ticks) {
            this.ticks = ticks;
        }
    }

    record Seat(Vec3 at, float yaw, boolean stands) {}

    public record Feels(Mood mood, int ticks) implements CustomPacketPayload {
        public static final Type<Feels> TYPE = new Type<>(Wayfarer.id("crowd"));
        public static final StreamCodec<ByteBuf, Feels> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.idMapper(index -> Mood.values()[index], Mood::ordinal), Feels::mood, ByteBufCodecs.VAR_INT, Feels::ticks, Feels::new);

        @Override
        public Type<Feels> type() {
            return TYPE;
        }
    }

    static List<Seat> seats(Grounds grounds) {
        if (seats == null || !grounds.equals(seated)) {
            seats = places(grounds);
            seated = grounds;
        }
        return seats;
    }

    private static List<Seat> places(Grounds grounds) {
        List<Seat> found = new ArrayList<>();
        for (int room = 0; room < Grounds.ROOMS; room++) {
            Frame side = grounds.side(room);
            for (int out = LOWEST; out >= HIGHEST; out -= 2) {
                for (int along = 2 - out; along <= out - 2; along++) {
                    int mix = Works.mix(new BlockPos(along * 7 + room, out, room * 13), 100);
                    boolean taken = room == 0 && Math.abs(along) > 4 && out < 16 || room == Slabs.LAST && along < -7 || room == 1 && along > 7 || Math.abs(along) < 2 && out < 13 || Math.abs(along) == 7 && out < 14;
                    if (taken || mix >= FULL || mix % 10 < EMPTY) {
                        continue;
                    }
                    Vec3 lean = Vec3.atLowerCornerOf(side.front().getNormal()).scale(LEANS);
                    found.add(new Seat(Vec3.atBottomCenterOf(side.at(along, Grounds.seat(room, out) + 1, out)).add(lean), side.front().toYRot(), mix % STANDS == 0));
                    along++;
                }
            }
        }
        for (int room = 0; room < Grounds.ROOMS; room++) {
            found.add(new Seat(Vec3.atBottomCenterOf(grounds.side(room).at(0, Grounds.seat(room, 9) + 1, 9)), grounds.side(room).front().toYRot(), true));
        }
        for (BlockPos fire : Temple.fires(grounds)) {
            for (int each = 0; each < 3; each++) {
                Vec3 off = Vec3.directionFromRotation(0, each * 120 + Works.mix(fire, 90)).scale(2.2);
                found.add(new Seat(Vec3.atBottomCenterOf(fire).add(off), Compasses.yaw(off, Vec3.ZERO), each == 2));
            }
        }
        return found;
    }

    static List<Person> all(ServerLevel level, Grounds grounds) {
        return level.getEntitiesOfClass(Person.class, new AABB(grounds.base()).inflate(CALM_BLOCKS), person -> person.isAlive() && person.who() == Who.WATCHER);
    }

    static void feel(ServerLevel level, Grounds grounds, Mood mood) {
        Feels feels = new Feels(mood, mood.ticks);
        Course.players(level, grounds, NEAR_BLOCKS).forEach(player -> PacketDistributor.sendToPlayer(player, feels));
        SoundEvent sound = switch (mood) {
            case CALM, SINGS -> Things.CROWD_SINGS.get();
            case CHEERS -> Things.CROWD_CHEERS.get();
            case LAUGHS -> Things.CROWD_LAUGHS.get();
            case WHISTLES -> Things.CROWD_WHISTLES.get();
        };
        List<Person> all = all(level, grounds);
        for (int each = 0; each < HEARD_FROM && !all.isEmpty(); each++) {
            Person one = all.get(level.getRandom().nextInt(all.size()));
            level.playSound(null, one.getX(), one.getY(), one.getZ(), sound, SoundSource.NEUTRAL, 2.5f, 0.75f + level.getRandom().nextFloat() * 0.5f);
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Jungle jungle = Jungle.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || jungle.festival().isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Grounds grounds = jungle.festival().get();
        if (Course.players(level, grounds, NEAR_BLOCKS).isEmpty()) {
            if (jungle.taken()) {
                goHome(level, jungle, grounds);
            }
            return;
        }
        Masons.hold(level, grounds.base(), Builders.REACH);
        if (!Land.loaded(level, grounds.base(), CALM_BLOCKS) || !level.areEntitiesLoaded(ChunkPos.asLong(grounds.base()))) {
            return;
        }
        Folk.gather(level, jungle, grounds);
        if (!jungle.shardSeen() && level.getNearestPlayer(grounds.shard().getX(), grounds.shard().getY(), grounds.shard().getZ(), SEEN_BLOCKS, false) != null) {
            jungle.seeShard();
        }
        come(level, grounds);
    }

    private static void come(ServerLevel level, Grounds grounds) {
        List<Seat> free = new ArrayList<>(seats(grounds));
        List<Person> all = all(level, grounds);
        free.removeIf(seat -> all.stream().anyMatch(person -> person.position().closerThan(seat.at(), 0.4)));
        free.stream().limit(COME_A_TIME).forEach(seat -> Works.spawn(level, Things.PERSON.get(), seat.at(), seat.yaw(), person -> {
            person.who(Who.WATCHER);
            person.posture(seat.stands() ? Person.Posture.STANDING : Person.Posture.SITTING);
            person.setNoGravity(true);
        }));
        for (Person person : all) {
            Player near = level.getNearestPlayer(person, LOOKS_BLOCKS);
            if (near != null) {
                person.watch(near);
            }
        }
    }

    private static void goHome(ServerLevel level, Jungle jungle, Grounds grounds) {
        all(level, grounds).forEach(Person::discard);
        Folk.part(level, jungle, grounds);
        jungle.goHome();
        jungle.show(level.getServer());
    }

    @SubscribeEvent
    static void wakes(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && (event.getEntity() instanceof Person person && Folk.parts(person) || Price.stays(event.getEntity()))
                && Jungle.of(level.getServer()).afterwards().filter(grounds -> grounds.near(event.getEntity().blockPosition(), CALM_BLOCKS)).isPresent()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void spawns(FinalizeSpawnEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && event.getEntity() instanceof Enemy && event.getSpawnType() == MobSpawnType.NATURAL
                && Jungle.of(level.getServer()).festival().filter(grounds -> grounds.near(event.getEntity().blockPosition(), CALM_BLOCKS)).isPresent()) {
            event.setSpawnCancelled(true);
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        seats = null;
        seated = null;
    }
}
