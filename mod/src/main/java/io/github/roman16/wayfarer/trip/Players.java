package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Players {
    private static final int BENCHES = 3;
    private static final int CHECK_TICKS = 10;
    private static final int GONE_BLOCKS = 40;
    private static final int HALF = 4;
    private static final int LOOK_BLOCKS = 40;
    private static final int REACH_BLOCKS = 32;
    private static final int SHOW_FROM = 11000;
    private static final int SHOW_UNTIL = 15500;
    private static final List<Person.Who> GUESTS = List.of(Person.Who.GUEST_MILLER, Person.Who.GUEST_GRANDMOTHER, Person.Who.GUEST_FARMER, Person.Who.GUEST_BAKER, Person.Who.GUEST_SHEPHERD);

    private static long asked = -1;
    private static UUID dragon;
    private static boolean playing;
    private static int applause;

    private Players() {}

    static void raise(ServerLevel level, Trip.Station station) {
        Direction front = station.facing().getOpposite();
        BlockPos middle = Land.ground(level, station.at().getX(), station.at().getZ()).above();
        Works.clear(level, middle, HALF * 3, 12);
        Works.trample(level, middle, HALF * 3);
        BlockPos stage = stage(station).atY(middle.getY());
        platform(level, stage, front);
        wagon(level, stage.relative(front.getOpposite(), 4), front);
        benches(level, middle, front);
        BlockPos fire = ground(level, middle.relative(front.getClockWise(), 9).relative(front, 2));
        level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        cast(level, stage, front, fire);
        for (int each = 0; each < 2; each++) {
            BlockPos at = ground(level, stage.relative(front.getOpposite(), 7).relative(front.getClockWise(), each * 3 - 1));
            Works.spawn(level, EntityType.HORSE, Vec3.atBottomCenterOf(at), front.toYRot() + 90, horse -> {
                horse.setTamed(true);
                horse.setPersistenceRequired();
            });
        }
    }

    private static BlockPos ground(ServerLevel level, BlockPos near) {
        return Land.ground(level, near.getX(), near.getZ()).above();
    }

    static BlockPos stage(Trip.Station station) {
        return station.at().relative(station.facing(), 5);
    }

    private static void platform(ServerLevel level, BlockPos stage, Direction front) {
        Direction side = front.getClockWise();
        for (int aside = -HALF; aside <= HALF; aside++) {
            for (int deep = -1; deep <= 2; deep++) {
                BlockPos at = stage.relative(side, aside).relative(front.getOpposite(), deep);
                Works.set(level, at, deep == -1 ? Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, side.getAxis()) : (aside + deep) % 3 == 0 ? Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState());
                Works.foot(level, at, Blocks.COARSE_DIRT.defaultBlockState());
                for (int up = 1; up < 6; up++) {
                    Works.set(level, at.above(up), Blocks.AIR);
                }
            }
            BlockPos step = stage.relative(side, aside).relative(front, 2);
            if (Math.abs(aside) <= 1) {
                Works.set(level, step, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, front.getOpposite()));
                Works.foot(level, step, Blocks.COARSE_DIRT.defaultBlockState());
            } else {
                BlockPos lamp = ground(level, step);
                if (Math.abs(aside) == HALF) {
                    Works.set(level, lamp, Blocks.LANTERN.defaultBlockState());
                }
            }
        }
        for (int end : new int[] {-HALF, HALF}) {
            for (int up = 1; up <= 4; up++) {
                Works.set(level, stage.relative(side, end).above(up), Blocks.SPRUCE_LOG);
                if (up > 1) {
                    Works.set(level, stage.relative(side, end - Integer.signum(end)).above(up), up == 2 ? Blocks.AIR : Blocks.RED_WOOL);
                }
                Works.set(level, stage.relative(side, end).relative(front.getOpposite(), 1).above(up), Blocks.RED_WOOL);
            }
        }
        for (int aside = -HALF; aside <= HALF; aside++) {
            Works.set(level, stage.relative(side, aside).above(5), aside % 2 == 0 ? Blocks.RED_WOOL : Blocks.YELLOW_WOOL);
            if (Math.abs(aside) == 2) {
                Works.set(level, stage.relative(side, aside).above(4), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }
    }

    private static Block scenery(int aside, int up) {
        boolean moon = aside == -2 && up == 4;
        boolean hill = up <= 2 - Math.abs(aside - 1) / 2 || up == 1;
        return moon ? Blocks.YELLOW_WOOL : hill ? (aside == 2 || aside == 3 ? Blocks.BROWN_WOOL : Blocks.GREEN_WOOL) : Blocks.BLUE_WOOL;
    }

    private static void wagon(ServerLevel level, BlockPos middle, Direction front) {
        Direction side = front.getClockWise();
        for (int aside = -HALF; aside <= HALF; aside++) {
            for (int deep = 0; deep < 4; deep++) {
                BlockPos at = middle.relative(side, aside).relative(front.getOpposite(), deep);
                boolean end = Math.abs(aside) == HALF;
                boolean wall = end || deep == 0 || deep == 3;
                Works.set(level, at, Blocks.AIR);
                Works.set(level, at.above(), Blocks.DARK_OAK_PLANKS);
                for (int up = 1; up <= 4; up++) {
                    boolean door = deep == 3 && aside == 0 && up < 3;
                    Block hide = deep == 0 && !end ? scenery(aside, up) : up == 1 ? Blocks.DARK_OAK_PLANKS : Math.floorMod(aside + deep, 2) == 0 ? Blocks.RED_WOOL : Blocks.WHITE_WOOL;
                    Works.set(level, at.above(up + 1), wall && !door ? hide : Blocks.AIR);
                }
                Works.set(level, at.above(6), deep == 1 || deep == 2 ? Blocks.RED_WOOL : Blocks.AIR);
                if (deep == 1 || deep == 2) {
                    continue;
                }
                Works.set(level, at.above(6), Blocks.DARK_OAK_SLAB);
            }
            if (Math.abs(aside) == 3) {
                for (int deep : new int[] {0, 3}) {
                    BlockPos wheel = middle.relative(side, aside).relative(front.getOpposite(), deep);
                    Works.set(level, wheel, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, front.getAxis()));
                    Works.foot(level, wheel, Blocks.COARSE_DIRT.defaultBlockState());
                }
            }
        }
    }

    private static void benches(ServerLevel level, BlockPos middle, Direction front) {
        Direction side = front.getClockWise();
        for (int row = 0; row < BENCHES; row++) {
            for (int aside = -3; aside <= 3; aside++) {
                if (aside == 0) {
                    continue;
                }
                BlockPos at = ground(level, middle.relative(front, row * 2 - 1).relative(side, aside));
                Works.set(level, at, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, front));
            }
        }
    }

    private static void cast(ServerLevel level, BlockPos stage, Direction front, BlockPos fire) {
        Direction side = front.getClockWise();
        put(level, stage.relative(side, -2).above(), front, Person.Who.BARD, Person.Posture.STANDING);
        put(level, stage.relative(side, 2).above(), front, Person.Who.LEADING_LADY, Person.Posture.STANDING);
        put(level, stage.relative(side, 1).relative(front.getOpposite(), 1).above(), front, Person.Who.KNIGHT_PLAYER, Person.Posture.STANDING);
        put(level, ground(level, fire.relative(side, 2)), side.getOpposite(), Person.Who.SICK_PLAYER, Person.Posture.DYING);
        for (int each = 0; each < GUESTS.size(); each++) {
            int row = each % BENCHES;
            int aside = each % 2 == 0 ? 2 - each / 3 : -1 - each / 2;
            BlockPos seat = ground(level, stage.relative(front, 4 + row * 2).relative(side, aside));
            put(level, seat.getY() > stage.getY() + 1 ? seat.below() : seat, front.getOpposite(), GUESTS.get(each), Person.Posture.SITTING);
        }
    }

    private static void put(ServerLevel level, BlockPos at, Direction facing, Person.Who who, Person.Posture posture) {
        Works.spawn(level, Things.PERSON.get(), Vec3.atBottomCenterOf(at), facing.toYRot(), person -> {
            person.who(who);
            person.posture(posture);
        });
    }

    private static Optional<Person> find(ServerLevel level, BlockPos stage, Person.Who who) {
        return level.getEntitiesOfClass(Person.class, new AABB(stage).inflate(LOOK_BLOCKS), person -> person.who() == who && person.isAlive()).stream().findFirst();
    }

    private static boolean evening(ServerLevel level) {
        long time = Math.floorMod(level.getDayTime(), (long) Level.TICKS_PER_DAY);
        return time >= SHOW_FROM && time <= SHOW_UNTIL;
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || trip.said("players.played")) {
            return;
        }
        ServerLevel level = server.overworld();
        trip.station(Trip.Kind.STAGE).filter(Trip.Station::raised).filter(station -> level.areEntitiesLoaded(ChunkPos.asLong(station.at()))).ifPresent(station -> {
            BlockPos stage = stage(station);
            find(level, stage, Person.Who.BARD).ifPresent(bard -> perform(level, trip, stage.atY(bard.getBlockY()), bard));
        });
    }

    private static void perform(ServerLevel level, Trip trip, BlockPos stage, Person bard) {
        if (dragon != null) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(dragon);
            if (player == null || !player.isAlive() || player.level() != level || !player.blockPosition().closerThan(stage, GONE_BLOCKS)) {
                Talks.stop(bard);
                dragon = null;
                playing = false;
            } else if (!playing && !Talks.about(bard) && Math.abs(player.getX() - stage.getX()) <= HALF && Math.abs(player.getZ() - stage.getZ()) <= HALF && player.getY() >= stage.getY() - 0.1) {
                playing = true;
                show(level, trip, stage, bard, player);
            }
            return;
        }
        long day = level.getDayTime() / Level.TICKS_PER_DAY;
        Player near = level.getNearestPlayer(bard, Balance.get().talk().startBlocks() + HALF);
        if (evening(level) && asked != day && near instanceof ServerPlayer player && !player.isSpectator() && !Talks.about(bard)) {
            asked = day;
            offer(level, trip, stage, bard);
        }
    }

    public static void greet(Person person, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Trip trip = Trip.of(player.server);
        if (Talks.about(person) || playing) {
            return;
        }
        switch (person.who()) {
            case BARD -> {
                if (trip.said("players.played")) {
                    Talks.start(Talk.with(person).say(Voice.BARD, "bard.wayfarer.after"));
                } else if (evening(level)) {
                    trip.station(Trip.Kind.STAGE).ifPresent(station -> offer(level, trip, stage(station).atY(person.getBlockY()), person));
                } else {
                    Talks.start(Talk.with(person).say(Voice.BARD, "bard.wayfarer.tonight"));
                }
            }
            case KNIGHT_PLAYER -> Talks.start(Talk.with(person).say(Voice.KNIGHT_PLAYER, "knight_player.wayfarer.tin"));
            case LEADING_LADY -> Talks.start(Talk.with(person).say(Voice.LEADING_LADY, "leading_lady.wayfarer.saved"));
            case SICK_PLAYER -> Talks.start(Talk.with(person).say(Voice.SICK_PLAYER, "sick_player.wayfarer.fever"));
            default -> {}
        }
    }

    private static void offer(ServerLevel level, Trip trip, BlockPos stage, Person bard) {
        Talk talk = Talk.with(bard).reach(REACH_BLOCKS).say(Voice.BARD, "bard.wayfarer.roar").say(Voice.BARD, "bard.wayfarer.fever");
        Answer yes = new Answer("bard.wayfarer.ask.try", () -> talk.say(Voice.BARD, "bard.wayfarer.steps").then(() -> nearest(level, bard).ifPresent(player -> {
            dragon = player.getUUID();
            if (!trip.said("players.mask")) {
                trip.say("players.mask");
                dress(player);
            }
        })));
        Answer no = new Answer("bard.wayfarer.ask.no", () -> talk.say(Voice.BARD, "bard.wayfarer.without"));
        Talks.start(talk.ask(yes, new Answer("bard.wayfarer.ask.what", () -> talk.say(Voice.BARD, "bard.wayfarer.loud").ask(yes, no)), no));
    }

    private static Optional<ServerPlayer> nearest(ServerLevel level, Person bard) {
        return level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.distanceTo(bard) < REACH_BLOCKS).stream().min(Comparator.comparingDouble(player -> player.distanceToSqr(bard)));
    }

    private static void dress(ServerPlayer player) {
        ItemStack mask = new ItemStack(Things.DRAGON_MASK.get());
        if (player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
            player.setItemSlot(EquipmentSlot.HEAD, mask);
        } else if (!player.getInventory().add(mask)) {
            player.drop(mask, false);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1, 0.8f);
    }

    private static void show(ServerLevel level, Trip trip, BlockPos stage, Person bard, ServerPlayer player) {
        applause = 0;
        Talk talk = Talk.with(bard).reach(REACH_BLOCKS);
        String[] parts = {"knight", "tower", "horse"};
        int part = 0;
        for (ServerPlayer friend : level.getPlayers(friend -> friend != player && !friend.isSpectator() && friend.distanceTo(bard) < REACH_BLOCKS)) {
            if (part < parts.length) {
                talk.say(Voice.BARD, "bard.wayfarer.part." + parts[part++], friend.getDisplayName());
            }
        }
        talk.say(Voice.BARD, "play.wayfarer.title").then(() -> react(level, stage, 1)).say(Voice.BARD, "play.wayfarer.mountains").ask(
                act(level, stage, "play.wayfarer.ask.roar", 1, () -> {
                    level.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 1.5f, 1.1f);
                    houses(level, trip, stage, talk.say(Voice.LEADING_LADY, "play.wayfarer.mama"), player);
                }),
                act(level, stage, "play.wayfarer.ask.flap", 1, () -> houses(level, trip, stage, talk.say(Voice.LEADING_LADY, "play.wayfarer.chicken"), player)),
                act(level, stage, "play.wayfarer.ask.bow", -1, () -> houses(level, trip, stage, talk.say(Voice.BARD, "play.wayfarer.later"), player)));
        Talks.start(talk);
    }

    private static Answer act(ServerLevel level, BlockPos stage, String key, int liked, Runnable then) {
        return new Answer(key, () -> {
            applause += liked;
            react(level, stage, liked);
            then.run();
        });
    }

    private static void houses(ServerLevel level, Trip trip, BlockPos stage, Talk talk, ServerPlayer player) {
        talk.say(Voice.LEADING_LADY, "play.wayfarer.houses").ask(
                act(level, stage, "play.wayfarer.ask.burn", 1, () -> {
                    Vec3 mouth = player.getEyePosition();
                    Vec3 way = player.getLookAngle();
                    for (int each = 1; each < 24; each++) {
                        Vec3 at = mouth.add(way.scale(each * 0.25));
                        level.sendParticles(ParticleTypes.FLAME, at.x, at.y - 0.2, at.z, 4, each * 0.02, each * 0.02, each * 0.02, 0.01);
                    }
                    level.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.PLAYERS, 1, 1.2f);
                    eye(level, trip, stage, talk, player);
                }),
                act(level, stage, "play.wayfarer.ask.innocent", -1, () -> eye(level, trip, stage, talk.say(Voice.BARD, "play.wayfarer.script"), player)),
                act(level, stage, "play.wayfarer.ask.count", 1, () -> {
                    talk.say(Voice.LEADING_LADY, "play.wayfarer.three");
                    if (trip.said(Company.FIRST)) {
                        talk.say(Voice.WAYFARER, "voice.wayfarer.question");
                    }
                    eye(level, trip, stage, talk, player);
                }));
    }

    private static void eye(ServerLevel level, Trip trip, BlockPos stage, Talk talk, ServerPlayer player) {
        talk.say(Voice.KNIGHT_PLAYER, "play.wayfarer.eye").ask(
                act(level, stage, "play.wayfarer.ask.fall", 2, () -> end(level, trip, stage, talk.say(Voice.KNIGHT_PLAYER, "play.wayfarer.fallen"), player)),
                act(level, stage, "play.wayfarer.ask.win", 0, () -> end(level, trip, stage, talk.say(Voice.KNIGHT_PLAYER, "play.wayfarer.ow"), player)),
                new Answer("play.wayfarer.ask.looking", () -> end(level, trip, stage, talk.say(Voice.NARRATOR, "play.wayfarer.silence").say(Voice.BARD, "play.wayfarer.mother"), player)));
    }

    private static void end(ServerLevel level, Trip trip, BlockPos stage, Talk talk, ServerPlayer player) {
        talk.then(() -> react(level, stage, applause >= 2 ? 3 : applause > 0 ? 1 : -1)).say(Voice.BARD, applause >= 2 ? "bard.wayfarer.clapped" : "bard.wayfarer.cabbage").say(Voice.BARD, "bard.wayfarer.keep").then(() -> {
            trip.say("players.played");
            dragon = null;
            playing = false;
        });
        if (trip.said(Company.FIRST)) {
            talk.say(Voice.WAYFARER, "voice.wayfarer.roars");
        }
    }

    private static void react(ServerLevel level, BlockPos stage, int liked) {
        for (Person guest : level.getEntitiesOfClass(Person.class, new AABB(stage).inflate(LOOK_BLOCKS), person -> person.who().guest())) {
            level.playSound(null, guest.blockPosition(), liked > 0 ? SoundEvents.VILLAGER_CELEBRATE : liked < 0 ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 1, 0.85f + level.getRandom().nextFloat() * 0.3f);
            if (liked > 0) {
                level.playSound(null, guest.blockPosition(), Things.CLAPS.get(), SoundSource.NEUTRAL, 1.5f, 0.9f + level.getRandom().nextFloat() * 0.2f);
                level.sendParticles(ParticleTypes.NOTE, guest.getX(), guest.getEyeY() + 0.5, guest.getZ(), liked, 0.3, 0.2, 0.3, 1);
            } else if (liked < 0) {
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, guest.getX(), guest.getEyeY() + 0.3, guest.getZ(), 1, 0.2, 0.1, 0.2, 0);
            }
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        applause = 0;
        asked = -1;
        dragon = null;
        playing = false;
    }
}
