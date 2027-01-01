package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Posture;
import io.github.roman16.wayfarer.people.Rider;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Guards;
import io.github.roman16.wayfarer.trip.Scenes;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import io.github.roman16.wayfarer.walk.RidersCoatItem;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Nights {
    static final String GUARD = "wayfarer.court";
    private static final double SEAT = 0.5;
    private static final float ALARMED = 1;
    private static final float CALMS = 0.04f;
    private static final float WARY = 0.45f;
    private static final int CHECK_TICKS = 5;
    private static final int LISTENS_TICKS = 50;
    private static final int MEETS_BLOCKS = 5;
    private static final int MURMURS_BLOCKS = 7;
    private static final int MURMURS_TICKS = 80;
    private static final int POSTS = 4;
    private static final int RESTS_TICKS = 50;
    private static final int TICKS_A_SECOND = 20;

    private static final Map<UUID, Integer> listening = new HashMap<>();
    private static final Map<Integer, Integer> rests = new HashMap<>();
    private static final Map<Integer, Integer> rounds = new HashMap<>();
    private static final Map<UUID, Float> wary = new HashMap<>();
    private static int naps;
    private static List<Stop> path;
    private static Frame walks;
    private static double walked;
    private static int stop;

    private Nights() {}

    private record Stop(Vec3 at, Optional<BlockPos> chair, float yaw) {}

    private static void go(List<Stop> path, Frame town, double right, int floor, double out) {
        Vec3 middle = Vec3.atBottomCenterOf(town.origin().above(Keep.floor(floor) + 1));
        Vec3 at = middle.add(Vec3.atLowerCornerOf(town.right().getNormal()).scale(right)).add(Vec3.atLowerCornerOf(town.front().getNormal()).scale(out));
        path.add(new Stop(at, Optional.empty(), 0));
    }

    private static void naps(List<Stop> path, BlockPos chair, float yaw) {
        path.add(new Stop(Vec3.atBottomCenterOf(chair), Optional.of(chair), yaw));
    }

    private static void climbs(List<Stop> path, Frame town, int from, int to) {
        int way = Integer.signum(to - from);
        for (int step = Keep.steps(from); step != Keep.steps(to) + way; step += way) {
            BlockPos at = Keep.step(town, step);
            path.add(new Stop(new Vec3(at.getX() + 0.5, town.origin().getY() + Keep.stair(step), at.getZ() + 0.5), Optional.empty(), 0));
        }
    }

    static List<Stop> path(Frame town) {
        if (path == null || !town.equals(walks)) {
            walks = town;
            path = plan(town);
            walked = 0;
            stop = 0;
            naps = 0;
        }
        return path;
    }

    private static List<Stop> plan(Frame town) {
        List<Stop> path = new ArrayList<>();
        naps(path, Keep.fireside(town), town.left().toYRot());
        for (int floor = 2; floor >= 1; floor--) {
            if (floor == 2) {
                go(path, town, -5, 2, 5);
                go(path, town, -4, 2, 2);
            } else {
                go(path, town, 7, 1, -7);
                go(path, town, 6, 1, -3);
                go(path, town, -4, 1, -3);
                go(path, town, -4, 1, 2);
                go(path, town, -6, 1, 5);
                naps(path, Keep.armchair(town), town.right().toYRot());
                go(path, town, -6, 1, 5);
                go(path, town, -4, 1, 2);
            }
            go(path, town, -4, floor, -3);
            go(path, town, 6, floor, -3);
            go(path, town, 7, floor, -7);
            go(path, town, 9, floor, -9);
            climbs(path, town, floor, floor - 1);
            go(path, town, 9, floor - 1, -9);
        }
        go(path, town, 6, 0, -6);
        go(path, town, 6, 0, -3);
        go(path, town, -5, 0, -3);
        go(path, town, -5, 0, -7);
        naps(path, Keep.bench(town), town.right().toYRot());
        go(path, town, -5, 0, -7);
        go(path, town, -5, 0, -3);
        go(path, town, 0, 0, -2);
        naps(path, Keep.headOfTable(town), town.front().toYRot());
        go(path, town, 0, 0, -2);
        go(path, town, 6, 0, -3);
        go(path, town, 7, 0, -7);
        go(path, town, 9, 0, -9);
        climbs(path, town, 0, 2);
        go(path, town, 9, 2, -9);
        go(path, town, 7, 2, -7);
        go(path, town, 6, 2, -3);
        go(path, town, -4, 2, -3);
        go(path, town, -4, 2, 2);
        go(path, town, -5, 2, 5);
        return List.copyOf(path);
    }

    static boolean nods() {
        return naps > 0;
    }

    static boolean guest(Frame town, Vec3 at) {
        Vec3 off = at.subtract(Vec3.atBottomCenterOf(town.origin()));
        double right = off.dot(Vec3.atLowerCornerOf(town.right().getNormal()));
        double out = off.dot(Vec3.atLowerCornerOf(town.front().getNormal()));
        return right > 2 && out > -1 && off.y > Keep.floor(1) && off.y < Keep.floor(2);
    }

    static List<ServerPlayer> intruders(ServerLevel level, Frame town) {
        return level.getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && !player.isSleeping() && Keep.inside(town, player.blockPosition()) && !guest(town, player.position()));
    }

    static void walk(ServerLevel level, Frame town, Person lord) {
        List<Stop> path = path(town);
        Stop now = path.get(stop);
        if (naps > 0) {
            naps--;
            if (naps == Balance.get().castle().napSeconds() * TICKS_A_SECOND - MURMURS_TICKS) {
                Talks.narrate(level.getPlayers(player -> player.distanceTo(lord) < MURMURS_BLOCKS), "castle.wayfarer.murmurs");
            }
            boolean stirs = level.getServer().getTickCount() % CHECK_TICKS == 0 && intruders(level, town).stream().anyMatch(player -> !player.isCrouching() && Guards.notices(level, lord, true, player) > 0);
            if (stirs || naps == 0) {
                naps = 0;
                lord.posture(Posture.STANDING);
                level.playSound(null, lord.blockPosition(), SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 0.5f, 0.6f);
                next(path);
            }
            return;
        }
        if (Talks.about(lord)) {
            return;
        }
        Vec3 to = now.at();
        Vec3 from = lord.position();
        double left = from.distanceTo(to);
        double pace = Balance.get().castle().wanders();
        if (left <= pace) {
            if (now.chair().isPresent()) {
                naps = Balance.get().castle().napSeconds() * TICKS_A_SECOND;
                lord.posture(Posture.NAPPING);
                lord.moveTo(to.x, to.y + SEAT, to.z, now.yaw(), 0);
                lord.setYBodyRot(now.yaw());
                lord.setYHeadRot(now.yaw());
                return;
            }
            lord.setPos(to);
            next(path);
            return;
        }
        Vec3 step = from.add(to.subtract(from).scale(pace / left));
        float yaw = Math.abs(to.x - from.x) + Math.abs(to.z - from.z) > 1.0E-3 ? Compasses.yaw(from, to) : lord.getYRot();
        lord.moveTo(step.x, step.y, step.z, yaw, 0);
        lord.setYBodyRot(yaw);
        lord.setYHeadRot(yaw);
        walked += pace;
        if (walked > 1.6) {
            walked = 0;
            level.playSound(null, lord.blockPosition(), SoundEvents.WOOD_STEP, SoundSource.NEUTRAL, 0.35f, 0.9f);
        }
    }

    private static void next(List<Stop> path) {
        stop = (stop + 1) % path.size();
    }

    static void begins(Frame town, Person lord) {
        List<Stop> path = path(town);
        int nearest = IntStream.range(0, path.size()).boxed().min(Comparator.comparingDouble(each -> path.get(each).at().distanceToSqr(lord.position()))).orElse(0);
        stop = (nearest + 1) % path.size();
        lord.posture(Posture.STANDING);
    }

    static boolean walking() {
        return path != null;
    }

    static List<Rider> guards(ServerLevel level, Frame town) {
        return level.getEntitiesOfClass(Rider.class, new AABB(town.at(0, Keep.floor(1), 0)).inflate(48), rider -> rider.isAlive() && rider.getTags().contains(GUARD));
    }

    private static BlockPos[] post(Frame town, int post) {
        int up = Hill.PLAZA + 1;
        return switch (post) {
            case 0 -> new BlockPos[] {town.at(-3, up, 12), town.at(-3, up, 12)};
            case 1 -> new BlockPos[] {town.at(7, up, 2), town.at(6, up, 8), town.at(-5, up, 8), town.at(-5, up, -2)};
            case 2 -> new BlockPos[] {town.at(8, Keep.floor(1) + 1, -3), town.at(-8, Keep.floor(1) + 1, -3)};
            default -> new BlockPos[] {town.at(-8, Keep.floor(2) + 1, -3), town.at(8, Keep.floor(2) + 1, -3)};
        };
    }

    private static int posted(Rider guard) {
        for (int post = 0; post < POSTS; post++) {
            if (guard.getTags().contains(GUARD + "." + post)) {
                return post;
            }
        }
        return 0;
    }

    static boolean changing(ServerLevel level) {
        Balance.Castle balance = Balance.get().castle();
        return level.getGameTime() / TICKS_A_SECOND % balance.changesSeconds() < balance.changeSeconds();
    }

    static void watch(ServerLevel level, Frame town, boolean night) {
        List<Rider> guards = guards(level, town);
        for (int post = guards.size(); post < POSTS; post++) {
            int free = post;
            while (guards.stream().map(Nights::posted).toList().contains(free % POSTS) && free < post + POSTS) {
                free++;
            }
            int place = free % POSTS;
            Works.spawn(level, Things.RIDER.get(), Vec3.atBottomCenterOf(post(town, place)[0]), 0, rider -> {
                rider.arm(1 + place % 2);
                rider.guard();
                rider.setInvulnerable(true);
                rider.addTag(GUARD);
                rider.addTag(GUARD + "." + place);
            });
        }
        boolean knows = Trip.of(level.getServer()).said(Scenes.SAVED);
        boolean changes = night && knows && changing(level);
        if (changes && level.getGameTime() / TICKS_A_SECOND % Balance.get().castle().changesSeconds() == 0 && level.getGameTime() % TICKS_A_SECOND < CHECK_TICKS) {
            Talks.narrate(intruders(level, town), "castle.wayfarer.changes");
        }
        for (Rider guard : guards) {
            if (!changes && night && notices(level, town, guard)) {
                continue;
            }
            round(level, town, guard, changes);
        }
    }

    private static void round(ServerLevel level, Frame town, Rider guard, boolean changes) {
        int post = posted(guard);
        BlockPos[] spots = post(town, post);
        if (changes && post > 0) {
            guard.walk(Vec3.atBottomCenterOf(spots[0]));
            guard.getLookControl().setLookAt(Vec3.atCenterOf(spots[0].relative(town.back(), 4)));
            return;
        }
        int round = rounds.getOrDefault(post, 0) % spots.length;
        Vec3 to = Vec3.atBottomCenterOf(spots[round]);
        if (guard.position().closerThan(to, 1.6)) {
            guard.halt();
            if (rests.merge(post, CHECK_TICKS, Integer::sum) >= RESTS_TICKS) {
                rests.put(post, 0);
                rounds.put(post, round + 1);
            }
        } else if (guard.position().distanceTo(to) > 24 || Math.abs(guard.getY() - to.y) > 3) {
            guard.moveTo(to);
        } else {
            guard.walk(to);
        }
    }

    private static boolean coat(Frame town, ServerPlayer player) {
        return RidersCoatItem.worn(player) && player.getY() < town.origin().getY() + Keep.floor(2);
    }

    private static boolean notices(ServerLevel level, Frame town, Rider guard) {
        int now = level.getServer().getTickCount();
        float before = wary.getOrDefault(guard.getUUID(), 0f);
        float most = 0;
        ServerPlayer noticed = null;
        for (ServerPlayer player : intruders(level, town)) {
            float notices = coat(town, player) ? 0 : Guards.notices(level, guard, false, player);
            if (notices > most) {
                most = notices;
                noticed = player;
            }
        }
        float after = noticed == null ? Math.max(0, before - CALMS) : before + most;
        wary.put(guard.getUUID(), after);
        if (noticed != null && after >= ALARMED) {
            caught(level, town, guard, Voice.RIDER, "guard.wayfarer.bed");
            return true;
        }
        if (noticed != null && before < WARY && after >= WARY) {
            listening.put(guard.getUUID(), now + LISTENS_TICKS);
            Talks.start(Talk.with(guard).say(Voice.RIDER, "guard.wayfarer.who"));
        }
        if (listening.getOrDefault(guard.getUUID(), 0) > now) {
            guard.halt();
            if (noticed != null) {
                guard.getLookControl().setLookAt(noticed, 40, 40);
            }
            return true;
        }
        return false;
    }

    static void meets(ServerLevel level, Frame town, Person lord) {
        if (naps > 0) {
            return;
        }
        intruders(level, town).stream().filter(player -> player.distanceTo(lord) < MEETS_BLOCKS && lord.hasLineOfSight(player) && Guards.notices(level, lord, false, player) > 0).findFirst().ifPresent(player -> caught(level, town, lord, Voice.LORD, "lord.wayfarer.meets"));
    }

    static void caught(ServerLevel level, Frame town, LivingEntity by, Voice voice, String line) {
        List<ServerPlayer> intruders = intruders(level, town);
        Talks.stop(by);
        Talks.start(Talk.with(by).reach(48).say(voice, line));
        Castle.of(level.getServer()).catches(level.getDayTime());
        Court.bring(level, town, intruders);
        wary.clear();
        listening.clear();
    }

    static void reach(ServerPlayer player, Person lord) {
        Optional<InteractionHand> hand = List.of(InteractionHand.values()).stream().filter(each -> fits(player.getItemInHand(each))).findFirst();
        Optional<ItemStack> tin = player.getInventory().items.stream().filter(stack -> stack.is(Things.TIN_CROWN_ITEM.get())).findFirst();
        Optional<ItemStack> instead = tin.or(() -> hand.map(player::getItemInHand));
        if (instead.isEmpty()) {
            Talks.narrate(List.of(player), "castle.wayfarer.hair");
            return;
        }
        ItemStack hat = instead.get().split(1);
        lord.setItemSlot(EquipmentSlot.HEAD, hat);
        lord.setDropChance(EquipmentSlot.HEAD, 0);
        player.serverLevel().playSound(null, lord.blockPosition(), SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 0.4f, 1.3f);
        Castle.of(player.server).swaps(player.server.overworld().getDayTime());
        Court.hands(player);
    }

    private static boolean fits(ItemStack stack) {
        Equipable worn = Equipable.get(stack);
        return worn != null && worn.getEquipmentSlot() == EquipmentSlot.HEAD;
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        Castle castle = Castle.of(event.getServer());
        if (castle.lived().isEmpty()) {
            return;
        }
        Frame town = castle.lived().get();
        Court.Hour hour = Court.hour(level, castle);
        if (!level.isPositionEntityTicking(town.at(0, Hill.PLAZA, 0)) || level.getNearestPlayer(town.origin().getX(), town.origin().getY() + Hill.PLAZA, town.origin().getZ(), 96, false) == null) {
            return;
        }
        boolean night = hour == Court.Hour.NIGHT;
        if (event.getServer().getTickCount() % CHECK_TICKS == 0) {
            watch(level, town, night);
        }
        if (!night) {
            if (path != null && hour == Court.Hour.COURT && !intruders(level, town).isEmpty()) {
                castle.catches(level.getDayTime());
                Court.bring(level, town, intruders(level, town));
            }
            naps = 0;
            path = null;
            return;
        }
        Court.lord(level, town).ifPresent(lord -> {
            walk(level, town, lord);
            if (event.getServer().getTickCount() % CHECK_TICKS == 0) {
                castle.crown(lord.blockPosition());
                meets(level, town, lord);
            }
        });
    }

    static void forget() {
        listening.clear();
        naps = 0;
        path = null;
        rests.clear();
        rounds.clear();
        stop = 0;
        walked = 0;
        walks = null;
        wary.clear();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
