package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Castle.Fate;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.people.Rounds.Spot;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Exodus {
    private static final List<Who> PEOPLE = List.of(Who.BAKER, Who.FLOWER_GIRL, Who.PAGE, Who.CANDLE_WOMAN, Who.DYER, Who.ROOFER, Who.FIDDLER, Who.INNKEEPER, Who.GATEKEEPER, Who.STEWARD, Who.LORD);
    private static final Block[] CLOTHS = {Blocks.CYAN_WOOL, Blocks.WHITE_WOOL, Blocks.YELLOW_WOOL, Blocks.RED_WOOL, Blocks.PURPLE_WOOL, Blocks.WHITE_WOOL};
    private static final int APART = 11;
    private static final int CARTS = 6;
    private static final int FIRST = 112;
    private static final int SEEN_BLOCKS = 224;
    private static final int UNSEEN_BLOCKS = 48;

    private Exodus() {}

    static Frame cart(ServerLevel level, Frame town, int each) {
        int aside = each % 2 == 0 ? -4 : 4;
        BlockPos at = town.at(aside, 0, FIRST + (CARTS - 1 - each) * APART);
        return new Frame(Land.ground(level, at.getX(), at.getZ()), town.front());
    }

    private static boolean loaded(ServerLevel level, Frame town) {
        return Land.loaded(level, town.at(0, 0, FIRST + CARTS * APART / 2), CARTS * APART / 2 + 8);
    }

    static Sketch load(Frame cart, int each) {
        Sketch sketch = new Sketch();
        Block cloth = CLOTHS[each % CLOTHS.length];
        Block[] goods = {Blocks.BARREL, Blocks.HAY_BLOCK, Blocks.BOOKSHELF, Blocks.LOOM, Blocks.DECORATED_POT, Blocks.BARREL};
        for (int right = -1; right <= 1; right++) {
            for (int out = -2; out <= 2; out++) {
                sketch.set(cart.at(right, 1, out), Houses.top(Blocks.SPRUCE_SLAB));
                boolean rim = Math.abs(right) == 1;
                int pile = Math.floorMod(right * 2 + out * 3 + each, 5);
                sketch.set(cart.at(right, 2, out), rim && out % 2 == 0 ? Blocks.SPRUCE_FENCE : goods[(pile + each) % goods.length]);
                sketch.set(cart.at(right, 3, out), pile == 0 && !rim ? goods[(each + 2) % goods.length] : Blocks.AIR);
            }
        }
        if (each % 3 != 1) {
            for (int out = -2; out <= 1; out++) {
                sketch.set(cart.at(-1, 3, out), out % 3 == 1 || out == -2 ? Blocks.SPRUCE_FENCE : Blocks.AIR);
                sketch.set(cart.at(1, 3, out), out % 3 == 1 || out == -2 ? Blocks.SPRUCE_FENCE : Blocks.AIR);
                for (int right = -1; right <= 1; right++) {
                    sketch.set(cart.at(right, 4, out), (out + 2) % 2 == 0 ? cloth : Blocks.WHITE_WOOL);
                }
            }
        } else {
            sketch.bed(cart.at(0, 3, -1), cart.front(), Blocks.CYAN_BED);
        }
        for (int flank : new int[] {-2, 2}) {
            for (int out : new int[] {-1, 2}) {
                sketch.set(cart.at(flank, 1, out), Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.OPEN, true).setValue(BlockStateProperties.HORIZONTAL_FACING, flank < 0 ? cart.left() : cart.right()));
            }
        }
        sketch.set(cart.at(0, 1, 3), Blocks.SPRUCE_FENCE);
        return sketch;
    }

    private static Spot spot(ServerLevel level, Frame town, Who who) {
        int place = PEOPLE.indexOf(who);
        int cart = place / 2;
        int out = FIRST + (CARTS - 1 - cart) * APART + (place % 2 == 0 ? 2 : -3);
        BlockPos at = Rounds.ground(level, town.at(who == Who.BAKER ? 0 : place % 2 == 0 ? 0 : 1, 0, out));
        return Spot.standing(at, Ashes.comes(level) || who == Who.LORD ? town.back() : town.front());
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Castle castle = Castle.of(server);
        if (server.getTickCount() % Rounds.CHECK_TICKS != 0 || castle.place().isEmpty() || castle.fate() != Fate.LEAVING && castle.fate() != Fate.BURNED) {
            return;
        }
        ServerLevel level = server.overworld();
        Frame town = castle.place().get();
        if (!Courtiers.asleep(level, town)) {
            Courtiers.empties(level, town);
        }
        if (!loaded(level, town) || level.getNearestPlayer(town.origin().getX(), town.origin().getY(), town.origin().getZ(), SEEN_BLOCKS, false) == null) {
            return;
        }
        boolean gone = castle.fate() == Fate.BURNED && level.getDayTime() / Level.TICKS_PER_DAY > castle.fateOn();
        Trip trip = Trip.of(server);
        for (int each = 0; each < CARTS; each++) {
            Frame cart = cart(level, town, each);
            String stands = "castle.cart." + each;
            boolean seen = level.getNearestPlayer(cart.origin().getX(), cart.origin().getY(), cart.origin().getZ(), UNSEEN_BLOCKS, false) != null;
            if (!gone && !trip.said(stands)) {
                trip.say(stands);
                raise(level, town, each);
            } else if (gone && trip.said(stands) && !seen) {
                trip.unsay(stands);
                clears(level, town, each);
            }
        }
        for (Who who : PEOPLE) {
            List<Person> here = outside(level, town, who);
            if (gone) {
                here.stream().filter(person -> !person.leaving()).forEach(person -> person.leave(Vec3.atLowerCornerOf(town.front().getNormal()), false));
            } else {
                Spot spot = spot(level, town, who);
                Rounds.walk(level, Rounds.only(level, here, spot, who), spot, from -> spot.at(), 1);
            }
        }
    }

    static List<Person> outside(ServerLevel level, Frame town, Who who) {
        return level.getEntitiesOfClass(Person.class, new AABB(town.at(0, 0, FIRST + CARTS * APART / 2)).inflate(CARTS * APART), person -> person.isAlive() && person.who() == who);
    }

    private static void raise(ServerLevel level, Frame town, int each) {
        Frame cart = cart(level, town, each);
        Sketch load = load(cart, each);
        if (load.blocks().keySet().stream().allMatch(at -> Works.hollow(level.getBlockState(at)))) {
            Works.clear(level, cart.origin().above(), 4, 6);
            load.raise(level, Integer.MAX_VALUE);
        }
    }

    private static void clears(ServerLevel level, Frame town, int each) {
        BlockPos column = town.at(each % 2 == 0 ? -4 : 4, 0, FIRST + (CARTS - 1 - each) * APART);
        for (int up = level.getMaxBuildHeight() - 1; up > level.getMinBuildHeight(); up--) {
            if (level.getBlockState(column.atY(up)).is(Blocks.SPRUCE_SLAB)) {
                load(new Frame(column.atY(up - 1), town.front()), each).blocks().forEach((at, state) -> {
                    if (level.getBlockState(at).is(state.getBlock())) {
                        Works.set(level, at, Blocks.AIR);
                    }
                });
                return;
            }
        }
    }
}
