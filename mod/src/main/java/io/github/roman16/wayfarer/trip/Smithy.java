package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Smithy {
    static final String TIP = "smithy.tip";
    private static final String TROUGH = "smithy.trough";
    private static final double TROUGH_BLOCKS = 3.5;
    private static final int CHECK_TICKS = 10;
    private static final int DEEP = 3;
    private static final int HIGH = 4;
    private static final int PAGES = 5;
    private static final int TALL = 16;
    private static final int WIDE = 4;

    private Smithy() {}

    private static Frame frame(Trip.Station station) {
        return new Frame(station.at(), station.facing().getOpposite());
    }

    static BlockPos trough(Trip.Station station) {
        return frame(station).at(-1, 1, 0);
    }

    static BlockPos lectern(Trip.Station station) {
        return frame(station).at(3, 1, 0);
    }

    private static Block stone(BlockPos at) {
        return switch (Works.mix(at, 6)) {
            case 0, 1 -> Blocks.MOSSY_COBBLESTONE;
            case 2 -> Blocks.STONE;
            default -> Blocks.COBBLESTONE;
        };
    }

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        BlockPos base = Land.ground(level, station.at().getX(), station.at().getZ());
        Frame frame = new Frame(base, station.facing().getOpposite());
        Works.clear(level, base.above(), WIDE + 4, TALL);
        ground(level, frame);
        walls(level, frame);
        roof(level, frame);
        hearth(level, frame);
        gear(level, frame);
        return base;
    }

    private static void ground(ServerLevel level, Frame frame) {
        for (int right = -WIDE - 3; right <= WIDE + 3; right++) {
            for (int out = -DEEP - 3; out <= DEEP + 4; out++) {
                BlockPos column = frame.at(right, 0, out);
                int beyond = Math.max(0, Math.max(Math.abs(right) - WIDE, Math.abs(out) - DEEP));
                BlockPos ground = Land.ground(level, column.getX(), column.getZ());
                int target = Mth.clamp(ground.getY(), frame.origin().getY() - beyond, frame.origin().getY() + beyond);
                BlockState top = level.getBlockState(ground);
                for (int y = target + HIGH + 4; y > target; y--) {
                    Works.set(level, column.atY(y), Blocks.AIR);
                }
                for (int y = target; y > ground.getY(); y--) {
                    Works.set(level, column.atY(y), Blocks.DIRT);
                }
                int mix = Works.mix(column, 7);
                boolean yard = out > DEEP && Math.abs(right) < WIDE;
                Works.set(level, column.atY(target), beyond == 0 ? (mix < 3 ? Blocks.COBBLESTONE : mix < 5 ? Blocks.GRAVEL : mix == 5 ? Blocks.MOSSY_COBBLESTONE : Blocks.COARSE_DIRT).defaultBlockState() : yard && mix < 4 ? Blocks.COARSE_DIRT.defaultBlockState() : top);
            }
        }
    }

    private static void walls(ServerLevel level, Frame frame) {
        for (int right = -WIDE; right <= WIDE; right++) {
            for (int out = -DEEP; out <= DEEP; out++) {
                boolean post = Math.abs(right) == WIDE && Math.abs(out) == DEEP || out == DEEP && Math.abs(right) == 1;
                boolean wall = out == -DEEP || Math.abs(right) == WIDE;
                if (!wall && !post) {
                    continue;
                }
                int stands = post ? HIGH : right == WIDE && out > 0 ? 1 + Works.mix(frame.at(right, 0, out), 2) : HIGH;
                for (int up = 1; up <= stands; up++) {
                    BlockPos at = frame.at(right, up, out);
                    boolean window = up == 2 && right == -WIDE && out == 0;
                    Works.set(level, at, post ? Blocks.STRIPPED_SPRUCE_LOG : window ? Blocks.AIR : up < 3 ? stone(at) : Works.mix(at, 6) == 0 ? Blocks.AIR : Blocks.SPRUCE_PLANKS);
                }
                Works.foot(level, frame.at(right, 0, out), Blocks.COBBLESTONE.defaultBlockState());
            }
        }
        for (int right = -WIDE; right <= WIDE; right++) {
            Works.set(level, frame.at(right, HIGH, DEEP), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, frame.right().getAxis()));
        }
    }

    private static void roof(ServerLevel level, Frame frame) {
        for (int right = -WIDE - 1; right <= WIDE + 1; right++) {
            for (int out = -DEEP - 1; out <= DEEP + 1; out++) {
                int up = HIGH + 1 + DEEP + 1 - Math.abs(out);
                BlockPos at = frame.at(right, up - 1, out);
                boolean fallen = out > -2 && right > 1 + Works.mix(frame.at(0, 0, out), 2) || Math.abs(out) > 1 && right < 1 && Works.mix(at, 11) == 0;
                if (fallen) {
                    continue;
                }
                BlockState tile = out == 0 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : Sketch.stairs(Blocks.DARK_OAK_STAIRS, out > 0 ? frame.back() : frame.front());
                Works.set(level, at, tile);
            }
        }
        for (int[] beam : new int[][] {{2, 1, 1}, {3, 1, 2}, {3, 2, 1}}) {
            Works.set(level, frame.at(beam[0], beam[1], beam[2]), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, frame.front().getAxis()));
        }
    }

    private static void hearth(ServerLevel level, Frame frame) {
        for (int right = -3; right <= -1; right++) {
            for (int up = 1; up <= HIGH + 6; up++) {
                boolean flue = right == -2;
                BlockPos at = frame.at(right, up, 1 - DEEP);
                if (up == 1 || up == 3 || flue && up > 3) {
                    Works.set(level, at, flue && up > HIGH ? Blocks.BRICKS : stone(at));
                }
            }
        }
        Works.set(level, frame.at(-3, 2, 1 - DEEP), stone(frame.at(-3, 2, 1 - DEEP)));
        Works.set(level, frame.at(-1, 2, 1 - DEEP), stone(frame.at(-1, 2, 1 - DEEP)));
        Works.set(level, frame.at(-2, 2, 1 - DEEP), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        Works.set(level, frame.at(-3, 1, 2 - DEEP), Blocks.COAL_BLOCK);
        Works.set(level, frame.at(-3, 1, 0), Blocks.DARK_OAK_FENCE);
        Works.set(level, frame.at(-3, 2, 0), Blocks.BROWN_WOOL);
    }

    private static void gear(ServerLevel level, Frame frame) {
        Works.set(level, frame.at(0, 1, 2 - DEEP), Blocks.DAMAGED_ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, frame.front()));
        Works.set(level, frame.at(-1, 1, 0), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MAX_FILL_LEVEL));
        Works.set(level, frame.at(2, 1, -2), Blocks.GRINDSTONE.defaultBlockState().setValue(GrindstoneBlock.FACE, AttachFace.FLOOR).setValue(HorizontalDirectionalBlock.FACING, frame.front()));
        Works.set(level, frame.at(3, 1, -2), Blocks.SMITHING_TABLE);
        Works.set(level, frame.at(-2, 1, 4), Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, frame.right().getAxis()));
        Works.set(level, frame.at(-3, 1, 4), Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, frame.right().getAxis()));
        Works.set(level, frame.at(1, 3, -1), Blocks.CHAIN);
        Works.set(level, frame.at(1, 2, -2), Blocks.COBWEB);
        BlockPos stand = frame.at(3, 1, 0);
        level.setBlockAndUpdate(stand, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, frame.left()).setValue(LecternBlock.HAS_BOOK, true));
        if (level.getBlockEntity(stand) instanceof LecternBlockEntity lectern) {
            lectern.setBook(diary());
        }
        BlockPos box = frame.at(3, 1, -1);
        level.setBlockAndUpdate(box, Blocks.BARREL.defaultBlockState());
        if (level.getBlockEntity(box) instanceof BarrelBlockEntity barrel) {
            barrel.setItem(4, new ItemStack(Items.IRON_INGOT, 6));
            barrel.setItem(12, new ItemStack(Items.COAL, 9));
            barrel.setItem(15, new ItemStack(Items.IRON_HORSE_ARMOR));
            barrel.setItem(22, new ItemStack(Items.LEATHER, 3));
        }
    }

    private static ItemStack diary() {
        List<Filterable<Component>> pages = IntStream.rangeClosed(1, PAGES).mapToObj(page -> Filterable.passThrough((Component) Component.translatable("diary.wayfarer." + page))).toList();
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Diary"), "", 0, pages, true));
        book.set(DataComponents.ITEM_NAME, Component.translatable("item.wayfarer.smiths_diary"));
        return book;
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || trip.said(TIP)) {
            return;
        }
        ServerLevel level = server.overworld();
        trip.station(Trip.Kind.SMITHY).filter(Trip.Station::raised).map(Smithy::trough).filter(level::isLoaded).ifPresent(trough -> {
            Vec3 glint = Vec3.atCenterOf(trough);
            List<ServerPlayer> near = level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.position().closerThan(glint, TROUGH_BLOCKS));
            if (level.random.nextInt(4) == 0) {
                level.sendParticles(ParticleTypes.END_ROD, glint.x, glint.y + 0.4, glint.z, 1, 0.1, 0, 0.1, 0.01);
            }
            if (!trip.said(TROUGH) && near.stream().anyMatch(player -> !Talks.hears(player) && Ruin.looks(player, glint))) {
                trip.say(TROUGH);
                Talks.narrate(near, "smithy.wayfarer.trough");
            }
        });
    }

    @SubscribeEvent
    static void reaches(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().dimension() != Level.OVERWORLD) {
            return;
        }
        Trip trip = Trip.of(player.server);
        if (!trip.said(TIP) && trip.station(Trip.Kind.SMITHY).filter(Trip.Station::raised).map(Smithy::trough).filter(event.getPos()::equals).isPresent()) {
            take(player, trip, event.getPos());
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    static void take(ServerPlayer player, Trip trip, BlockPos trough) {
        trip.say(TIP);
        ItemStack tip = new ItemStack(Things.KNIFE_TIP.get());
        if (!player.getInventory().add(tip)) {
            player.drop(tip, false);
        }
        player.serverLevel().playSound(null, trough, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1, 1.2f);
        if (trip.said(Company.FIRST)) {
            Talks.start(Talk.everywhere(Voice.WAYFARER, player.server).say(Voice.WAYFARER, "voice.wayfarer.knife"));
        }
    }
}
