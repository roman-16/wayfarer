package io.github.roman16.wayfarer.desert;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Works;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Camp {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final TicketType<ChunkPos> TICKET = TicketType.create("wayfarer_camp", Comparator.comparingLong(ChunkPos::toLong), 200);
    private static final String THEIR_CAMEL = "wayfarer.their_camel";
    private static final int APART = 48;
    private static final int CHECK_TICKS = 20;
    private static final int HELD_CHUNKS = 3;
    private static final int LOADED_BLOCKS = 32;
    private static final int LOOK_BLOCKS = 40;
    private static final int LOST_BLOCKS = 384;
    private static final int UNSEEN_BLOCKS = 144;
    private static final Set<BlockPos> refused = new HashSet<>();

    private Camp() {}

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Desert desert = Desert.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || desert.middle().isEmpty() || desert.shard() == Region.Shard.TAKEN) {
            return;
        }
        ServerLevel level = server.overworld();
        List<ServerPlayer> guests = level.getPlayers(player -> desert.holds(player.getX(), player.getZ(), 1.5));
        if (guests.isEmpty()) {
            return;
        }
        Optional<BlockPos> camp = desert.camp();
        boolean stays = camp.filter(at -> Math.hypot(at.getX() - desert.x(), at.getZ() - desert.z()) < LOST_BLOCKS || seen(guests, at)).isPresent();
        if (!stays) {
            next(desert, guests).ifPresent(at -> move(level, desert, camp, at));
        }
    }

    private static boolean seen(List<ServerPlayer> guests, BlockPos at) {
        return guests.stream().anyMatch(player -> Math.hypot(player.getX() - at.getX(), player.getZ() - at.getZ()) < UNSEEN_BLOCKS);
    }

    static Optional<BlockPos> next(Desert desert, List<ServerPlayer> guests) {
        BlockPos middle = desert.middle().orElseThrow();
        return Rocks.near(middle, desert.x(), desert.z(), LOST_BLOCKS).stream().filter(rock -> rock.kind() == Rocks.Kind.CAMP).map(rock -> new BlockPos(rock.x(), 0, rock.z())).filter(at -> !refused.contains(at) && !seen(guests, at))
                .min(Comparator.comparingDouble(at -> Math.abs(Math.hypot(at.getX() - desert.x(), at.getZ() - desert.z()) - APART)));
    }

    private static boolean ready(ServerLevel level, BlockPos at) {
        ChunkPos chunk = new ChunkPos(at);
        level.getChunkSource().addRegionTicket(TICKET, chunk, HELD_CHUNKS, chunk);
        return Land.loaded(level, at, LOADED_BLOCKS) && level.areEntitiesLoaded(chunk.toLong());
    }

    private static void move(ServerLevel level, Desert desert, Optional<BlockPos> from, BlockPos to) {
        boolean there = ready(level, to);
        if (!from.map(at -> ready(level, at)).orElse(true) || !there) {
            return;
        }
        BlockPos hearth = hearth(level, to);
        BlockState rock = level.getBlockState(hearth.below());
        if (rock.is(Hearing.GROUND) || !rock.getFluidState().isEmpty() || !plan(Pitch.level(level, hearth.getY()), hearth).free()) {
            refused.add(to);
            return;
        }
        from.ifPresent(at -> leave(level, at));
        pitch(level, desert, to);
    }

    private static BlockPos hearth(ServerLevel level, BlockPos to) {
        BlockPos ground = Land.ground(level, to.getX(), to.getZ());
        return level.getBlockState(ground).is(Blocks.CAMPFIRE) ? ground : ground.above();
    }

    static void pitch(ServerLevel level, Desert desert, BlockPos to) {
        BlockPos at = hearth(level, to);
        Pitch pitch = plan(Pitch.level(level, at.getY()), at);
        pitch.raise();
        tether(level, pitch.post(at.offset(-5, 0, 7)));
        desert.camp(at);
        settle(level, at, List.of(Person.Who.OLD_SINGER, Person.Who.SINGER, Person.Who.DRUMMER));
        Works.spawn(level, Things.PERSON.get(), Vec3.atBottomCenterOf(at.offset(9, 0, 4)), Direction.EAST.toYRot(), girl -> {
            girl.who(Person.Who.GIRL);
            girl.posture(Person.Posture.SITTING);
        });
        LOGGER.info("the Singers camp at {}", at.toShortString());
    }

    static Pitch plan(Pitch pitch, BlockPos at) {
        pitch.fire(at);
        pitch.round(at.offset(0, 0, -5), Direction.NORTH, 0);
        pitch.ridge(at.offset(-6, 0, 1), Direction.WEST, 1);
        pitch.awning(at.offset(1, 0, 6), Direction.SOUTH, 0);
        pitch.ridge(at.offset(6, 0, -2), Direction.EAST, 2);
        pitch.mast(at.offset(-6, 0, -7));
        return pitch;
    }

    static void settle(ServerLevel level, BlockPos fire, List<Person.Who> folk) {
        int each = 0;
        for (Person.Who who : folk) {
            Direction side = Direction.from2DDataValue(each++);
            BlockPos seat = Land.ground(level, fire.relative(side, 3).getX(), fire.relative(side, 3).getZ()).above();
            Works.spawn(level, Things.PERSON.get(), Vec3.atBottomCenterOf(seat), side.getOpposite().toYRot(), person -> {
                person.who(who);
                person.posture(Person.Posture.SITTING);
            });
        }
    }

    private static void tether(ServerLevel level, BlockPos post) {
        if (!near(level, post, Camel.class).isEmpty()) {
            return;
        }
        level.setBlockAndUpdate(post, Blocks.ACACIA_FENCE.defaultBlockState());
        for (int each = 0; each < 2; each++) {
            Works.spawn(level, EntityType.CAMEL, Vec3.atBottomCenterOf(Land.ground(level, post.getX() + 2 - each * 4, post.getZ() + 1).above()), 40 + each * 170, camel -> {
                camel.setPersistenceRequired();
                camel.addTag(THEIR_CAMEL);
                camel.setLeashedTo(LeashFenceKnotEntity.getOrCreateKnot(level, post), true);
            });
        }
    }

    private static <T extends Entity> List<T> near(ServerLevel level, BlockPos at, Class<T> kind) {
        return level.getEntitiesOfClass(kind, new AABB(at).inflate(LOOK_BLOCKS), Entity::isAlive);
    }

    static Optional<Person> singer(ServerLevel level, BlockPos camp, Person.Who who) {
        return near(level, camp, Person.class).stream().filter(person -> person.who() == who).findFirst();
    }

    static void leave(ServerLevel level, BlockPos at) {
        near(level, at, Person.class).stream().filter(person -> person.who().sings()).forEach(Entity::discard);
        near(level, at, Camel.class).stream().filter(camel -> camel.getTags().contains(THEIR_CAMEL)).forEach(camel -> {
            camel.dropLeash(true, false);
            camel.discard();
        });
        near(level, at, LeashFenceKnotEntity.class).forEach(Entity::discard);
        level.removeBlock(at.offset(-5, 0, 7), false);
        plan(Pitch.level(level, at.getY()), at).strike();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        refused.clear();
    }
}
