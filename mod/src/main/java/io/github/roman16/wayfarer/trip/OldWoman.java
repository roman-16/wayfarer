package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.mountain.Mountains;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.town.Lamps;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class OldWoman {
    private static final int CHECK_TICKS = 10;
    private static final double SEAT = 0.5;
    private static final double THERE_BLOCKS = 1.6;
    private static final int UNSEEN_BLOCKS = 32;
    private static final double WALK_PACE = 0.8;

    private OldWoman() {}

    static Optional<Person> at(ServerLevel level, Forest.Home home) {
        return Evenings.near(level, home.middle(), Person.Who.OLD_WOMAN);
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        Forest forest = Forest.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || forest.home().filter(home -> level.areEntitiesLoaded(ChunkPos.asLong(home.middle()))).isEmpty()) {
            return;
        }
        Forest.Home home = forest.home().get();
        torch(level, forest, home);
        at(level, home).ifPresent(woman -> {
            sits(level, forest, home, woman);
            Player visitor = level.getNearestPlayer(woman, Balance.get().talk().startBlocks());
            if (visitor instanceof ServerPlayer player && !player.isSpectator() && news(level, forest, player)) {
                greet(woman, player);
            }
        });
    }

    private static boolean news(ServerLevel level, Forest forest, ServerPlayer player) {
        Trip trip = Trip.of(level.getServer());
        if (forest.shard() == Region.Shard.TAKEN) {
            return waits(forest) && forest.gift() && trip.said(Company.gift(forest)) && !Talks.about(Voice.WAYFARER) || brings(player, forest);
        }
        return !trip.said("old_woman") || brings(player, forest);
    }

    static boolean waits(Forest forest) {
        return forest.shard() == Region.Shard.TAKEN && forest.told() == Forest.Told.NOTHING;
    }

    static boolean moment(ServerLevel level, Forest forest) {
        return waits(forest) || forest.told() != Forest.Told.NOTHING && level.getDayTime() < forest.toldAt() + Balance.get().town().herMomentTicks();
    }

    private static boolean brings(ServerPlayer player, Forest forest) {
        return !forest.horseBack() && player.getInventory().contains(stack -> stack.is(Things.LITTLE_HORSE_ITEM.get()));
    }

    public static void greet(Person woman, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Forest forest = Forest.of(level.getServer());
        Trip trip = Trip.of(level.getServer());
        if (Talks.about(woman) || level.getDayTime() < forest.crossUntil()) {
            return;
        }
        Talk talk = Talk.with(woman);
        if (brings(player, forest)) {
            horse(level, forest, talk, player);
        } else if (forest.shard() == Region.Shard.TAKEN) {
            after(level, forest, talk);
        } else if (!trip.said("old_woman")) {
            trip.say("old_woman");
            ask(level, forest, talk.say(Voice.OLD_WOMAN, "old_woman.wayfarer.torch").say(Voice.OLD_WOMAN, "old_woman.wayfarer.supper"));
        } else if (forest.shard() == Region.Shard.LEFT) {
            talk.say(Voice.OLD_WOMAN, "old_woman.wayfarer.burns");
        } else {
            ask(level, forest, talk.say(Voice.OLD_WOMAN, "old_woman.wayfarer.supper"));
        }
        Talks.start(talk);
    }

    private static void ask(ServerLevel level, Forest forest, Talk talk) {
        Trip trip = Trip.of(level.getServer());
        List<Answer> answers = new ArrayList<>();
        if (!trip.said("old_woman.who")) {
            answers.add(new Answer("old_woman.wayfarer.ask.who", () -> {
                trip.say("old_woman.who");
                ask(level, forest, talk.say(Voice.OLD_WOMAN, "old_woman.wayfarer.everyone").say(Voice.OLD_WOMAN, "old_woman.wayfarer.dragon"));
            }));
        }
        if (forest.shardSeen()) {
            answers.add(new Answer("old_woman.wayfarer.ask.keep", () -> talk.say(Voice.OLD_WOMAN, "old_woman.wayfarer.way").then(() -> Shards.leave(level.getServer(), forest))));
        }
        answers.add(new Answer("old_woman.wayfarer.ask.tell", () -> {
            if (!forest.horseBack()) {
                talk.say(Voice.OLD_WOMAN, "old_woman.wayfarer.door").say(Voice.OLD_WOMAN, "old_woman.wayfarer.horse");
            }
        }));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private static void horse(ServerLevel level, Forest forest, Talk talk, ServerPlayer player) {
        talk.say(Voice.OLD_WOMAN, "old_woman.wayfarer.ear").say(Voice.OLD_WOMAN, "old_woman.wayfarer.father").then(() -> {
            ServerPlayer giver = level.getServer().getPlayerList().getPlayer(player.getUUID());
            if (giver != null && takes(giver, forest)) {
                talk.say(Voice.OLD_WOMAN, "old_woman.wayfarer.moles");
                forest.home().ifPresent(home -> level.setBlockAndUpdate(Mine.sill(home), Things.LITTLE_HORSE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, home.facing())));
            }
        });
    }

    private static boolean takes(ServerPlayer giver, Forest forest) {
        for (int slot = 0; !forest.horseBack() && slot < giver.getInventory().getContainerSize(); slot++) {
            ItemStack stack = giver.getInventory().getItem(slot);
            if (stack.is(Things.LITTLE_HORSE_ITEM.get())) {
                stack.shrink(1);
                forest.bringHorse();
                ItemStack pickaxe = new ItemStack(Things.FATHERS_PICKAXE.get());
                if (!giver.getInventory().add(pickaxe)) {
                    giver.drop(pickaxe, false);
                }
                giver.level().playSound(null, giver.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 1);
                return true;
            }
        }
        return false;
    }

    private static void after(ServerLevel level, Forest forest, Talk talk) {
        if (!forest.gift()) {
            talk.say(Voice.OLD_WOMAN, "old_woman.wayfarer.lamp");
            return;
        }
        switch (forest.told()) {
            case NOTHING -> talk.say(Voice.OLD_WOMAN, "old_woman.wayfarer.lamp").say(Voice.OLD_WOMAN, "old_woman.wayfarer.told").ask(
                    new Answer("old_woman.wayfarer.ask.truth", () -> talk.say(Voice.OLD_WOMAN, "old_woman.wayfarer.truth").then(() -> tell(level, forest, Forest.Told.TRUTH)).say(Voice.OLD_WOMAN, "old_woman.wayfarer.thanks")),
                    new Answer("old_woman.wayfarer.ask.lie", () -> talk.say(Voice.OLD_WOMAN, "old_woman.wayfarer.lie").then(() -> tell(level, forest, Forest.Told.LIE))));
            case LIE -> talk.say(Voice.OLD_WOMAN, "old_woman.wayfarer.minute");
            case TRUTH -> talk.say(Voice.OLD_WOMAN, burns(level, forest) ? "old_woman.wayfarer.yours" : "old_woman.wayfarer.rest");
        }
    }

    private static void tell(ServerLevel level, Forest forest, Forest.Told what) {
        forest.tell(what, level.getDayTime());
        if (what == Forest.Told.LIE) {
            forest.home().ifPresent(home -> Mine.layTable(level, home));
        }
    }

    private static void sits(ServerLevel level, Forest forest, Forest.Home home, Person woman) {
        BlockPos seat = forest.told() == Forest.Told.LIE ? home.at(0, 1, 0) : home.at(-2, 1, 4);
        boolean there = woman.blockPosition().closerThan(seat, THERE_BLOCKS);
        if (there && woman.posture() == Person.Posture.SITTING || Talks.about(woman)) {
            return;
        }
        if (there || level.getNearestPlayer(woman, UNSEEN_BLOCKS) == null) {
            float yaw = (forest.told() == Forest.Told.LIE ? home.facing().getOpposite() : home.facing()).toYRot();
            woman.getNavigation().stop();
            woman.moveTo(seat.getX() + 0.5, seat.getY() + SEAT, seat.getZ() + 0.5, yaw, 0);
            woman.setYBodyRot(yaw);
            woman.setYHeadRot(yaw);
            woman.posture(Person.Posture.SITTING);
        } else if (woman.getNavigation().isDone()) {
            woman.posture(Person.Posture.STANDING);
            woman.getNavigation().moveTo(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5, 1, WALK_PACE);
        }
    }

    private static void torch(ServerLevel level, Forest forest, Forest.Home home) {
        BlockPos at = home.lamp();
        if (forest.told() != Forest.Told.TRUTH) {
            return;
        }
        boolean burns = burns(level, forest) && Mountains.of(level.getServer()).guest().filter(Person.Who.OLD_WOMAN::equals).isEmpty();
        BlockState torch = Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, home.facing().getCounterClockWise());
        BlockState now = level.getBlockState(at);
        if (burns && !now.is(Blocks.WALL_TORCH)) {
            level.setBlockAndUpdate(at, torch);
        } else if (!burns && now.is(Blocks.WALL_TORCH)) {
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        }
    }

    private static boolean burns(ServerLevel level, Forest forest) {
        return Lamps.evening(level) && level.getDayTime() >= nextEvening(forest.toldAt());
    }

    private static long nextEvening(long after) {
        int lit = Balance.get().town().herLampTicks();
        return (Math.floorDiv(after - lit, (long) Level.TICKS_PER_DAY) + 1) * Level.TICKS_PER_DAY + lit;
    }

    public static void struck(ServerLevel level, Person woman) {
        Forest forest = Forest.of(level.getServer());
        if (level.getDayTime() < forest.crossUntil()) {
            return;
        }
        forest.cross((level.getDayTime() / Level.TICKS_PER_DAY + 1) * Level.TICKS_PER_DAY);
        Talks.start(Talk.with(woman).say(Voice.OLD_WOMAN, "old_woman.wayfarer.struck"));
    }
}
