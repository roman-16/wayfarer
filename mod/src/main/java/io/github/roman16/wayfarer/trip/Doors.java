package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.people.Rounds.Rest;
import io.github.roman16.wayfarer.people.Rounds.Spot;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Cottages.Cottage;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Doors {
    static final int HIS = 8;
    static final int MISSING = 7;
    private static final double PACE = 0.8;
    private static final int APART = 14;
    private static final int ASIDE = 11;
    private static final int AWAKE_CHUNKS = 2;
    private static final int BENCH = 4;
    private static final int COUNTS_TICKS = 250;
    private static final int COUNTS_TO = 3000;
    private static final int EVENING = 12600;
    private static final int GREETS_BLOCKS = 7;
    private static final int HOUSES = 12;
    private static final int MORNING = 23400;
    private static final int NEAR_BLOCKS = 96;
    private static final int NEIGHBOURS = 6;
    private static final int PAGES = 4;
    private static final int ROAD = 2;
    private static final int ROUGHEST = 12;
    private static final int[] VILLAGERS = {1, 4, 9, 11, 12};
    private static final String OLD_LIST = "item.wayfarer.old_list";

    private Doors() {}

    static Frame frame(Trip.Station station) {
        return new Frame(station.at(), station.facing().getOpposite());
    }

    private static BlockPos plot(Frame street, int number) {
        int right = number % 2 == 1 ? -ASIDE : ASIDE;
        int out = APART * 5 / 2 - (number - 1) / 2 * APART;
        return street.at(right, 0, out);
    }

    static BlockPos hole(Trip.Station station) {
        return plot(frame(station), MISSING).atY(station.at().getY());
    }

    static BlockPos bench(Frame street) {
        return plot(street, MISSING).relative(street.right(), 6).relative(street.front(), 5);
    }

    private static Cottage cottage(ServerLevel level, Frame street, int number) {
        BlockPos plot = plot(street, number);
        BlockPos base = Land.ground(level, plot.getX(), plot.getZ());
        return new Cottage(new Frame(base, number % 2 == 1 ? street.right() : street.left()), number, 4 + number * 5 % 7 / 4, 3);
    }

    static Cottage his(ServerLevel level, Trip.Station station) {
        Frame street = frame(station);
        BlockPos plot = plot(street, HIS);
        for (int y = station.at().getY() + ROUGHEST; y > station.at().getY() - ROUGHEST; y--) {
            Cottage cottage = new Cottage(new Frame(plot.atY(y), street.left()), HIS, 4 + HIS * 5 % 7 / 4, 3);
            if (level.getBlockState(cottage.lectern()).is(Blocks.LECTERN)) {
                return cottage;
            }
        }
        return new Cottage(new Frame(plot, street.left()), HIS, 4 + HIS * 5 % 7 / 4, 3);
    }

    static Optional<String> refuses(ServerLevel level, Trip.Station station) {
        Frame street = frame(station);
        List<BlockPos> grounds = IntStream.rangeClosed(1, HOUSES).mapToObj(number -> plot(street, number)).map(plot -> Land.ground(level, plot.getX(), plot.getZ())).toList();
        if (grounds.stream().anyMatch(ground -> !level.getFluidState(ground).isEmpty())) {
            return Optional.of("water runs there");
        }
        int most = grounds.stream().mapToInt(BlockPos::getY).max().orElseThrow();
        int least = grounds.stream().mapToInt(BlockPos::getY).min().orElseThrow();
        return most - least > ROUGHEST ? Optional.of("the ground is too steep") : Optional.empty();
    }

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        BlockPos base = Land.ground(level, station.at().getX(), station.at().getZ());
        Frame street = new Frame(base, station.facing().getOpposite());
        List<Cottage> cottages = new ArrayList<>();
        for (int number = 1; number <= HOUSES; number++) {
            BlockPos plot = plot(street, number);
            BlockPos ground = Land.ground(level, plot.getX(), plot.getZ());
            Works.clear(level, ground.above(), ASIDE - 2, Holes.TALL);
            if (number != MISSING) {
                cottages.add(cottage(level, street, number));
            }
        }
        cottages.forEach(cottage -> {
            level(level, cottage);
            Cottages.build(level, cottage);
        });
        pave(level, street, cottages);
        bench(level, street);
        Holes.cut(level, hole(new Trip.Station(base, station.facing(), true)));
        cottages.stream().filter(cottage -> cottage.number() == HIS).forEach(his -> lists(level, his));
        int along = APART * 3 + ASIDE;
        Works.prune(level, new BoundingBox(base).inflatedBy(along, Holes.TALL, along));
        for (int number : VILLAGERS) {
            cottages.stream().filter(cottage -> cottage.number() == number).forEach(cottage -> settle(level, cottage.step()));
        }
        return base;
    }

    private static void level(ServerLevel level, Cottage cottage) {
        Frame frame = cottage.frame();
        int reach = Math.max(cottage.wide(), cottage.deep()) + 4;
        for (int right = -reach; right <= reach; right++) {
            for (int out = -reach; out <= reach; out++) {
                BlockPos column = frame.at(right, 0, out);
                BlockPos ground = Land.ground(level, column.getX(), column.getZ());
                int beyond = Math.max(0, Math.max(Math.abs(right) - cottage.wide() - 2, Math.abs(out) - cottage.deep() - 2));
                int target = Math.clamp(ground.getY(), frame.origin().getY() - beyond, frame.origin().getY() + beyond);
                for (int y = Math.max(ground.getY(), target) + 3; y > target; y--) {
                    Works.set(level, column.atY(y), Blocks.AIR);
                }
                for (int y = ground.getY(); y < target; y++) {
                    Works.set(level, column.atY(y), Blocks.DIRT);
                }
                Works.set(level, column.atY(target), Blocks.GRASS_BLOCK);
            }
        }
    }

    private static Block paving(BlockPos at) {
        return switch (Works.mix(at, 6)) {
            case 0 -> Blocks.GRAVEL;
            case 1 -> Blocks.COARSE_DIRT;
            case 2 -> Blocks.COBBLESTONE;
            default -> Blocks.DIRT_PATH;
        };
    }

    private static void pave(ServerLevel level, Frame street, List<Cottage> cottages) {
        int half = APART * 3 + 2;
        int[] heights = IntStream.rangeClosed(-half, half).map(out -> ground(level, street.at(0, 0, out))).toArray();
        smooth(heights);
        for (int out = -half; out <= half; out++) {
            for (int right = -ROAD - 1; right <= ROAD + 1; right++) {
                BlockPos column = street.at(right + (int) Math.round(Math.sin(out * 0.12)), 0, out);
                bring(level, column, heights[out + half]);
                if (Math.abs(right) <= ROAD) {
                    surface(level, column);
                }
            }
        }
        for (Cottage cottage : cottages) {
            for (int out = cottage.deep() + 2; out < ASIDE - 1; out++) {
                surface(level, cottage.frame().at(0, 0, out));
            }
        }
        for (int out = -half; out <= half; out += APART) {
            BlockPos at = street.at(4, 0, out);
            BlockPos foot = Land.ground(level, at.getX(), at.getZ()).above();
            Works.join(level, foot, Blocks.OAK_FENCE.defaultBlockState());
            Works.join(level, foot.above(), Blocks.OAK_FENCE.defaultBlockState());
            Works.set(level, foot.above(2), Blocks.LANTERN);
        }
    }

    private static int ground(ServerLevel level, BlockPos column) {
        return Land.ground(level, column.getX(), column.getZ()).getY();
    }

    private static void smooth(int[] heights) {
        for (int each = 1; each < heights.length; each++) {
            heights[each] = Math.clamp(heights[each], heights[each - 1] - 1, heights[each - 1] + 1);
        }
        for (int each = 1; each < heights.length - 1; each++) {
            if (heights[each - 1] == heights[each + 1]) {
                heights[each] = heights[each - 1];
            }
        }
    }

    private static void bring(ServerLevel level, BlockPos column, int height) {
        int ground = ground(level, column);
        for (int y = Math.max(ground, height) + 2; y > height; y--) {
            Works.set(level, column.atY(y), Blocks.AIR);
        }
        for (int y = ground; y < height; y++) {
            Works.set(level, column.atY(y), Blocks.DIRT);
        }
        Works.set(level, column.atY(height), Blocks.GRASS_BLOCK);
    }

    private static void surface(ServerLevel level, BlockPos column) {
        BlockPos ground = Land.ground(level, column.getX(), column.getZ());
        if (level.getFluidState(ground).isEmpty()) {
            Works.set(level, ground.above(2), Blocks.AIR);
            Works.set(level, ground.above(), Blocks.AIR);
            Works.set(level, ground, paving(ground));
        }
    }

    private static void bench(ServerLevel level, Frame street) {
        BlockPos first = bench(street);
        int height = Land.ground(level, first.getX(), first.getZ()).getY();
        for (int each = 0; each < BENCH; each++) {
            BlockPos seat = first.relative(street.back(), each).atY(height + 1);
            for (int down = 1; down <= 3; down++) {
                Works.set(level, seat.below(down), Blocks.GRASS_BLOCK);
                Works.set(level, seat.relative(street.left()).below(down), Blocks.GRASS_BLOCK);
            }
            Works.set(level, seat.above(), Blocks.AIR);
            Works.set(level, seat, Sketch.stairs(Blocks.SPRUCE_STAIRS, street.left()));
            for (int up = 0; up < 2; up++) {
                Works.set(level, seat.relative(street.left()).above(up), Blocks.STRIPPED_SPRUCE_LOG);
            }
        }
        Cottages.sign(level, first.atY(height + 2), street.right(), DyeColor.BROWN, Map.of(1, Component.literal("M A R"), 2, Component.literal("~ ~ ~")));
    }

    private static BlockPos seat(ServerLevel level, Frame street) {
        BlockPos seat = bench(street).relative(street.back());
        return Land.ground(level, seat.getX(), seat.getZ());
    }

    private static ItemStack book(String name, String pages) {
        List<Filterable<Component>> texts = IntStream.rangeClosed(1, PAGES).mapToObj(page -> Filterable.passThrough((Component) Component.translatable(pages + page))).toList();
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Houses"), "", 0, texts, true));
        book.set(DataComponents.ITEM_NAME, Component.translatable(name));
        return book;
    }

    private static void lists(ServerLevel level, Cottage his) {
        level.setBlockAndUpdate(his.lectern(), Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, his.frame().front()).setValue(LecternBlock.HAS_BOOK, true));
        if (level.getBlockEntity(his.lectern()) instanceof LecternBlockEntity lectern) {
            lectern.setBook(book("item.wayfarer.this_list", "list.wayfarer.this."));
        }
        if (level.getBlockEntity(his.chest()) instanceof ChestBlockEntity chest) {
            chest.setItem(13, book(OLD_LIST, "list.wayfarer.old."));
            chest.setItem(4, new ItemStack(Items.PAPER, 7));
            chest.setItem(11, new ItemStack(Items.FEATHER, 2));
            chest.setItem(22, new ItemStack(Items.INK_SAC, 3));
        }
    }

    private static void settle(ServerLevel level, BlockPos at) {
        Works.spawn(level, EntityType.VILLAGER, Vec3.atBottomCenterOf(at), 0, villager -> {
            villager.setInvulnerable(true);
            villager.setPersistenceRequired();
            villager.setVillagerData(villager.getVillagerData().setType(VillagerType.byBiome(level.getBiome(at))));
        });
    }

    static Optional<Person> find(ServerLevel level, BlockPos middle, Who who) {
        return level.getEntitiesOfClass(Person.class, new AABB(middle).inflate(NEAR_BLOCKS), person -> person.isAlive() && person.who() == who).stream().findFirst();
    }

    private static boolean old(ItemStack stack) {
        return stack.is(Items.WRITTEN_BOOK) && stack.get(DataComponents.ITEM_NAME) instanceof Component name && name.getContents() instanceof TranslatableContents words && words.getKey().equals(OLD_LIST);
    }

    @SubscribeEvent
    static void reads(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player && old(event.getItemStack())) {
            Trip.of(player.server).say(Counting.READ);
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        Optional<Trip.Station> raised = trip.station(Trip.Kind.COUNT).filter(Trip.Station::raised);
        if (server.getTickCount() % Rounds.CHECK_TICKS != 0 || raised.isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        BlockPos middle = raised.get().at();
        if (level.getNearestPlayer(middle.getX(), middle.getY(), middle.getZ(), NEAR_BLOCKS, false) == null || !Rounds.awake(level, middle, AWAKE_CHUNKS)) {
            return;
        }
        Frame street = frame(raised.get());
        Cottage his = his(level, raised.get());
        round(level, middle, Who.COUNTING_MAN, man(level, street, his));
        round(level, middle, Who.NEIGHBOUR, neighbour(level, street));
        Vec3 board = Vec3.atCenterOf(Rounds.ground(level, bench(street)));
        level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.position().closerThan(board, 4)).stream().filter(player -> !trip.said(Counting.BENCH) && !Talks.hears(player) && Ruin.looks(player, board)).findFirst().ifPresent(player -> {
            trip.say(Counting.BENCH);
            Talks.narrate(List.of(player), "count.wayfarer.bench");
        });
        find(level, middle, Who.COUNTING_MAN).filter(man -> !trip.said(Counting.MET) && !man.isSleeping() && !Talks.about(man)).ifPresent(man -> {
            if (level.getNearestPlayer(man, GREETS_BLOCKS) instanceof ServerPlayer player && !player.isSpectator() && !Talks.hears(player)) {
                Counting.greet(man, player);
            }
        });
    }

    private static void round(ServerLevel level, BlockPos middle, Who who, Spot spot) {
        Rounds.walk(level, Rounds.only(level, level.getEntitiesOfClass(Person.class, new AABB(middle).inflate(NEAR_BLOCKS), person -> person.isAlive() && person.who() == who), spot, who), spot, from -> spot.at(), PACE);
    }

    private static Spot man(ServerLevel level, Frame street, Cottage his) {
        long time = Rounds.time(level);
        if (time >= EVENING && time < MORNING) {
            return Rounds.inBed(level, his.bed()).orElseGet(() -> Spot.standing(his.frame().at(0, 1, 1), his.frame().front()));
        }
        if (time < COUNTS_TO) {
            int number = (int) (time / COUNTS_TICKS) % HOUSES + 1;
            BlockPos plot = plot(street, number);
            BlockPos before = plot.relative(number % 2 == 1 ? street.right() : street.left(), ASIDE - 2);
            return Spot.around(Rounds.ground(level, before), plot, Rest.STANDS);
        }
        return Rounds.seat(level, seat(level, street), street.right());
    }

    private static Spot neighbour(ServerLevel level, Frame street) {
        long time = Rounds.time(level);
        BlockPos plot = plot(street, NEIGHBOURS);
        BlockPos at = plot.relative(street.left(), time >= EVENING && time < MORNING ? 1 : ASIDE - 5).relative(street.back(), time >= EVENING && time < MORNING ? 0 : 3);
        return Spot.around(Rounds.ground(level, at), street.origin(), Rest.STANDS);
    }
}
