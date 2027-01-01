package io.github.roman16.wayfarer.village;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.people.Rounds.Rest;
import io.github.roman16.wayfarer.people.Rounds.Spot;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import io.github.roman16.wayfarer.village.Homes.Home;
import io.github.roman16.wayfarer.village.Village.Size;
import io.github.roman16.wayfarer.walk.BoarKing;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Townsfolk {
    private static final String LIVES = "wayfarer.lives_here";
    private static final double PACE = 0.9;
    private static final int CALM_BLOCKS = 56;
    private static final int EVENING = 12600;
    private static final int GATHERS = 5;
    private static final int GREETS_BLOCKS = 7;
    private static final int HOMES_CHUNKS = 3;
    private static final int MORNING = 23400;
    private static final int NEAR_BLOCKS = 144;

    private Townsfolk() {}

    static List<Villager> villagers(ServerLevel level, Frame frame) {
        return level.getEntitiesOfClass(Villager.class, new AABB(frame.origin()).inflate(NEAR_BLOCKS, level.getHeight(), NEAR_BLOCKS), villager -> villager.isAlive() && villager.getTags().contains(LIVES));
    }

    static Optional<Person> find(ServerLevel level, Frame frame, Who who) {
        return level.getEntitiesOfClass(Person.class, new AABB(frame.origin()).inflate(NEAR_BLOCKS, level.getHeight(), NEAR_BLOCKS), person -> person.isAlive() && person.who() == who).stream().findFirst();
    }

    static void comes(ServerLevel level, Village village, Frame frame) {
        List<Home> homes = Plan.homes(village.size()).stream().filter(home -> home != Plan.mayors()).toList();
        while (village.settlers() < homes.size()) {
            BlockPos step = homes.get(village.settlers()).step(frame);
            village.settlerComes();
            Works.spawn(level, EntityType.VILLAGER, Vec3.atBottomCenterOf(step), 0, villager -> {
                villager.addTag(LIVES);
                villager.setInvulnerable(true);
                villager.setPersistenceRequired();
                villager.setVillagerData(villager.getVillagerData().setType(VillagerType.byBiome(level.getBiome(step))));
            });
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Village village = Village.of(server);
        if (server.getTickCount() % Rounds.CHECK_TICKS != 0 || village.standing().isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Frame frame = village.standing().get();
        BlockPos middle = frame.origin();
        if (level.getNearestPlayer(middle.getX(), middle.getY(), middle.getZ(), NEAR_BLOCKS, false) == null || !Rounds.awake(level, middle, HOMES_CHUNKS)) {
            return;
        }
        comes(level, village, frame);
        boolean outside = village.burned() || DragonNight.comes();
        if (outside) {
            villagers(level, frame).forEach(villager -> gathers(villager, frame));
        }
        round(level, frame, Who.MAYOR, mayor(level, village, frame, outside));
        if (village.size().ordinal() >= Size.MARKET.ordinal()) {
            round(level, frame, Who.MERCHANT, outside ? Spot.around(Rounds.ground(level, Plan.gathering(frame).relative(frame.left(), 3)), Plan.ownFire(frame), Rest.STANDS) : Spot.standing(Plan.stall(frame), frame.left()));
        }
        boar(level, village, frame);
        stone(level, village, frame);
        if (!DragonNight.comes()) {
            find(level, frame, Who.MAYOR).filter(mayor -> Mayor.news(village, level, mayor)).ifPresent(mayor -> {
                if (level.getNearestPlayer(mayor, GREETS_BLOCKS) instanceof ServerPlayer player && !player.isSpectator() && !Talks.hears(player)) {
                    Mayor.greet(mayor, player);
                }
            });
        }
    }

    private static void round(ServerLevel level, Frame frame, Who who, Spot spot) {
        Rounds.walk(level, Rounds.only(level, level.getEntitiesOfClass(Person.class, new AABB(frame.origin()).inflate(NEAR_BLOCKS, level.getHeight(), NEAR_BLOCKS), person -> person.isAlive() && person.who() == who), spot, who), spot, from -> spot.at(), PACE);
    }

    private static Spot mayor(ServerLevel level, Village village, Frame frame, boolean outside) {
        if (outside) {
            return Spot.around(Rounds.ground(level, Plan.gathering(frame)), frame.origin(), Rest.STANDS);
        }
        long time = Rounds.time(level);
        if (time >= EVENING && time < MORNING) {
            Home home = Plan.mayors();
            Optional<Spot> bed = time > EVENING + 1000 ? Rounds.inBed(level, home.bed(frame)) : Optional.empty();
            return bed.orElseGet(() -> Spot.standing(home.frame(frame).at(0, 1, 2), home.side().of(frame)));
        }
        Direction looks = frame.front();
        return Spot.standing(Plan.desk(frame).relative(looks), looks);
    }

    private static void gathers(Villager villager, Frame frame) {
        BlockPos to = Plan.gathering(frame).offset(Works.mix(villager.blockPosition().atY(villager.getId()), GATHERS * 2) - GATHERS, 0, Works.mix(villager.blockPosition().atY(-villager.getId()), GATHERS * 2) - GATHERS);
        if (villager.isSleeping()) {
            villager.stopSleeping();
        }
        if (!villager.blockPosition().closerThan(Plan.gathering(frame), GATHERS * 2.5)) {
            villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(to, 1, 2));
        }
    }

    static void rescue(ServerLevel level, Frame frame) {
        BlockPos gathering = Plan.gathering(frame);
        int each = 0;
        for (Villager villager : villagers(level, frame)) {
            if (!villager.blockPosition().closerThan(gathering, GATHERS * 2.5)) {
                BlockPos at = Rounds.ground(level, gathering.offset(each % GATHERS - 2, 0, each / GATHERS - 1));
                villager.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            }
            each++;
        }
    }

    private static void stone(ServerLevel level, Village village, Frame frame) {
        if (village.size() != Size.MARKET || !village.helps()) {
            return;
        }
        BlockPos gap = Plan.gap(frame);
        if (level.getBlockState(gap).canBeReplaced()) {
            level.sendParticles(ParticleTypes.END_ROD, gap.getX() + 0.5, gap.getY() + 0.5, gap.getZ() + 0.5, 2, 0.2, 0.2, 0.2, 0.01);
            return;
        }
        level.playSound(null, gap, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3, 0.8f);
        Talks.narrate(level.getPlayers(player -> player.position().closerThan(Vec3.atCenterOf(gap), NEAR_BLOCKS / 2.0)), "village.wayfarer.fits");
        village.helped(level.getDayTime());
    }

    private static void boar(ServerLevel level, Village village, Frame frame) {
        BlockPos field = Plan.field(frame);
        if (village.boarDead() || !village.fieldMade() || !Rounds.awake(level, field, HOMES_CHUNKS)) {
            return;
        }
        List<BoarKing> boars = level.getEntitiesOfClass(BoarKing.class, new AABB(field).inflate(NEAR_BLOCKS, level.getHeight(), NEAR_BLOCKS), BoarKing::isAlive);
        if (boars.isEmpty()) {
            BlockPos at = Rounds.ground(level, field);
            Works.spawn(level, Things.BOAR_KING.get(), Vec3.atBottomCenterOf(at), frame.left().toYRot(), boar -> boar.digs(at, level.getServer().getPlayerCount()));
        }
    }

    @SubscribeEvent
    static void spawns(FinalizeSpawnEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && event.getEntity() instanceof Enemy && event.getSpawnType() == MobSpawnType.NATURAL
                && Village.of(level.getServer()).standing().filter(frame -> event.getEntity().blockPosition().closerThan(frame.origin(), CALM_BLOCKS)).isPresent()) {
            event.setSpawnCancelled(true);
        }
    }
}
