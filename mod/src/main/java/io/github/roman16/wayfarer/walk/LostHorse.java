package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class LostHorse extends Horse {
    private static final EntityDataAccessor<String> MOOD = SynchedEntityData.defineId(LostHorse.class, EntityDataSerializers.STRING);
    private static final double WALKS = 1.1;
    private static final int ALONE_BLOCKS = 96;
    private static final int ARRIVED = 2;
    private static final int ASKS_BLOCKS = 5;
    private static final int AWAY_BLOCKS = 256;
    private static final int CHECK_TICKS = 20;
    private static final int CLUES = 3;
    private static final int COMES = 13600;
    private static final int COMES_BLOCKS = 26;
    private static final int FARTHEST = 48;
    private static final int FIRE_BLOCKS = 6;
    private static final int GOES = 22600;
    private static final int GRAVE_BLOCKS = 20;
    private static final int LAID_NEAR = 2;
    private static final int LAID_FAR = 4;
    private static final int MORNING = 23200;
    private static final int NEAREST = 30;
    private static final int NOON = 6000;
    private static final int SPOTS = 32;
    private static final int STONES = 8;
    private static final int VANISHES_BLOCKS = 11;
    private static final int WALK_TICKS = 1200;

    private boolean asked;
    private BlockPos fire = BlockPos.ZERO;
    private int walked;

    public enum Mood {
        COMES,
        LEAVES,
        RESTS,
        SEEKS,
        TAME,
        WAITS
    }

    public LostHorse(EntityType<? extends LostHorse> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOOD, Mood.SEEKS.name());
    }

    public Mood mood() {
        return Mood.valueOf(entityData.get(MOOD));
    }

    private void mood(Mood mood) {
        entityData.set(MOOD, mood.name());
        boolean tame = mood == Mood.TAME;
        for (Goal.Flag flag : Goal.Flag.values()) {
            goalSelector.setControlFlag(flag, tame);
        }
    }

    @Override
    protected void randomizeAttributes(RandomSource random) {
        Balance.Horse balance = Balance.get().horse();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(balance.health());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(balance.speed());
        getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(balance.jump());
        setHealth(getMaxHealth());
    }

    private void appear(Mood mood) {
        randomizeAttributes(getRandom());
        equipSaddle(new ItemStack(Items.SADDLE), null);
        mood(mood);
    }

    @Override
    public boolean canEatGrass() {
        return mood() == Mood.TAME;
    }

    @Override
    protected boolean canPerformRearing() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return mood() == Mood.TAME && super.isPushable();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return (mood() == Mood.TAME || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) && super.hurt(source, amount);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (mood() == Mood.TAME) {
            return super.mobInteract(player, hand);
        }
        if (mood() == Mood.WAITS && player instanceof ServerPlayer) {
            ask();
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (mood() != Mood.TAME && tickCount == 1) {
            mood(mood());
        }
        ServerLevel level = (ServerLevel) level();
        long time = time(level);
        Player near = level.getNearestPlayer(this, ALONE_BLOCKS);
        switch (mood()) {
            case SEEKS -> seeks(level, near, time);
            case COMES -> {
                Vec3 beside = beside();
                if (position().distanceTo(beside) < ARRIVED || ++walked > WALK_TICKS) {
                    lies(level, beside);
                } else if (tickCount % CHECK_TICKS == 0) {
                    getNavigation().moveTo(beside.x, beside.y, beside.z, WALKS);
                }
            }
            case RESTS -> {
                if (time > MORNING || time < NOON) {
                    mood(Mood.WAITS);
                    playSound(SoundEvents.HORSE_BREATHE, 1.5f, 0.9f);
                }
            }
            case WAITS -> {
                if (near == null || time > COMES && time < MORNING) {
                    discard();
                } else {
                    getLookControl().setLookAt(near);
                    if (near.distanceTo(this) < ASKS_BLOCKS && !asked) {
                        ask();
                    }
                }
            }
            case LEAVES -> {
                if (near == null || near.distanceTo(this) > FARTHEST || ++walked > WALK_TICKS) {
                    vanish(level);
                } else if (tickCount % CHECK_TICKS == 0) {
                    Vec3 away = position().subtract(near.position()).multiply(1, 0, 1).normalize().scale(FIRE_BLOCKS * 2);
                    getNavigation().moveTo(getX() + away.x, getY(), getZ() + away.z, WALKS * 1.5);
                }
            }
            case TAME -> {}
        }
    }

    private static long time(ServerLevel level) {
        return Math.floorMod(level.getDayTime(), (long) Level.TICKS_PER_DAY);
    }

    private Vec3 beside() {
        Vec3 off = position().subtract(Vec3.atBottomCenterOf(fire)).multiply(1, 0, 1);
        Vec3 way = off.length() < 0.1 ? new Vec3(1, 0, 0) : off.normalize();
        BlockPos at = BlockPos.containing(Vec3.atBottomCenterOf(fire).add(way.scale(LAID_FAR + 1)));
        return Vec3.atBottomCenterOf(Land.ground((ServerLevel) level(), at.getX(), at.getZ()).above());
    }

    private void lies(ServerLevel level, Vec3 at) {
        getNavigation().stop();
        if (position().distanceTo(at) > ARRIVED) {
            moveTo(at.x, at.y, at.z);
        }
        mood(Mood.RESTS);
        playSound(SoundEvents.HORSE_BREATHE, 1.5f, 0.7f);
        Talks.narrate(level.getPlayers(player -> player.distanceTo(this) < ALONE_BLOCKS / 2.0), "horse.wayfarer.rests");
    }

    private void seeks(ServerLevel level, Player near, long time) {
        if (near == null || time < COMES || time > MORNING) {
            vanish(level);
            return;
        }
        getLookControl().setLookAt(near, 60, 30);
        Vec3 off = near.position().subtract(position());
        float yaw = (float) Math.toDegrees(Math.atan2(-off.x, off.z));
        setYRot(Mth.approachDegrees(getYRot(), yaw, 6));
        setYBodyRot(getYRot());
        if (near.distanceTo(this) < VANISHES_BLOCKS && near instanceof ServerPlayer player && !player.isSpectator()) {
            Trip trip = Trip.of(level.getServer());
            for (int clue = 1; clue <= CLUES; clue++) {
                if (!trip.said("horse.clue." + clue)) {
                    trip.say("horse.clue." + clue);
                    Talks.narrate(level.getPlayers(other -> other.distanceTo(this) < ALONE_BLOCKS / 2.0), "horse.wayfarer.clue." + clue);
                    break;
                }
            }
            vanish(level);
            stand(level, player, FARTHEST);
        }
    }

    private void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1, getZ(), 24, 0.6, 0.6, 0.6, 0.02);
        discard();
    }

    private void ask() {
        if (Talks.about(this) || !(level() instanceof ServerLevel level)) {
            return;
        }
        Trip trip = Trip.of(level.getServer());
        asked = true;
        Talk talk = Talk.with(this).say(Voice.NARRATOR, "horse.wayfarer.waits");
        Talks.start(talk.ask(new Answer("horse.wayfarer.ask.come", () -> {
            trip.say("horse.done");
            if (level.getNearestPlayer(this, ALONE_BLOCKS) instanceof ServerPlayer player) {
                setOwnerUUID(player.getUUID());
            }
            setTamed(true);
            mood(Mood.TAME);
            playSound(SoundEvents.HORSE_AMBIENT, 1.5f, 1);
            level.sendParticles(ParticleTypes.HEART, getX(), getY() + 1.6, getZ(), 7, 0.6, 0.3, 0.6, 0);
            talk.say(Voice.NARRATOR, "horse.wayfarer.comes");
        }), new Answer("horse.wayfarer.ask.go", () -> {
            trip.say("horse.done");
            walked = 0;
            mood(Mood.LEAVES);
            talk.say(Voice.NARRATOR, "horse.wayfarer.leaves");
        })));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("fire", NbtUtils.writeBlockPos(fire));
        tag.putString("mood", mood().name());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        fire = NbtUtils.readBlockPos(tag, "fire").orElse(BlockPos.ZERO);
        if (tag.contains("mood")) {
            mood(Mood.valueOf(tag.getString("mood")));
        }
    }

    private static Optional<LostHorse> here(ServerLevel level) {
        List<LostHorse> found = new ArrayList<>();
        level.getEntities().getAll().forEach(entity -> {
            if (entity instanceof LostHorse horse && horse.mood() != Mood.TAME) {
                found.add(horse);
            }
        });
        return found.stream().findFirst();
    }

    public static boolean laid(ServerLevel level, BlockPos fire) {
        Predicate<BlockPos> stone = at -> level.getBlockState(at).is(Things.SMALL_STONE.get());
        long ring = BlockPos.betweenClosedStream(fire.offset(-1, -1, -1), fire.offset(1, 1, 1)).filter(stone).count();
        long outside = BlockPos.betweenClosedStream(fire.offset(-LAID_FAR, -2, -LAID_FAR), fire.offset(LAID_FAR, 2, LAID_FAR))
                .filter(at -> Math.max(Math.abs(at.getX() - fire.getX()), Math.abs(at.getZ() - fire.getZ())) >= LAID_NEAR).filter(stone).count();
        return ring >= STONES && outside == 1;
    }

    private static Optional<BlockPos> his(ServerLevel level, Trip trip, ServerPlayer player) {
        if (trip.begin().closerToCenterThan(player.position(), GRAVE_BLOCKS)) {
            return Optional.of(trip.begin());
        }
        return BlockPos.findClosestMatch(player.blockPosition(), FIRE_BLOCKS, 3, at -> CampfireBlock.isLitCampfire(level.getBlockState(at)) && laid(level, at));
    }

    @SubscribeEvent
    static void comes(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (server.getTickCount() % (CHECK_TICKS * 2) != 0 || Regions.done(server) < 2 || trip.said("horse.done")) {
            return;
        }
        ServerLevel level = server.overworld();
        long time = time(level);
        if (time < COMES || time > GOES) {
            return;
        }
        Optional<LostHorse> here = here(level);
        if (here.filter(horse -> horse.mood() != Mood.SEEKS).isPresent()) {
            return;
        }
        List<ServerPlayer> players = level.getPlayers(player -> player.isAlive() && !player.isSpectator());
        for (ServerPlayer player : players) {
            Optional<BlockPos> fire = his(level, trip, player);
            if (fire.isPresent()) {
                here.ifPresent(horse -> horse.vanish(level));
                call(level, player, fire.get());
                return;
            }
        }
        long day = level.getDayTime() / Level.TICKS_PER_DAY;
        if (here.isEmpty() && !trip.said("horse.night." + day)) {
            players.stream().filter(player -> open(level, player)).findFirst().filter(player -> stand(level, player, NEAREST)).ifPresent(player -> trip.say("horse.night." + day));
        }
    }

    private static boolean open(ServerLevel level, ServerPlayer player) {
        return level.canSeeSky(player.blockPosition()) && Regions.all(level.getServer()).stream().flatMap(region -> region.beam().stream())
                .allMatch(beam -> Math.hypot(beam.getX() - player.getX(), beam.getZ() - player.getZ()) > AWAY_BLOCKS);
    }

    public static boolean stand(ServerLevel level, ServerPlayer player, int nearest) {
        record Spot(BlockPos at, double worth) {}
        List<Spot> spots = new ArrayList<>();
        Vec3 look = Vec3.directionFromRotation(0, player.getYHeadRot());
        for (int each = 0; each < SPOTS; each++) {
            double out = nearest + level.getRandom().nextDouble() * (FARTHEST - NEAREST);
            Vec3 at = player.position().add(look.yRot((float) Math.toRadians(level.getRandom().nextInt(140) - 70)).scale(out));
            if (!level.isLoaded(BlockPos.containing(at))) {
                continue;
            }
            BlockPos ground = Land.ground(level, Mth.floor(at.x), Mth.floor(at.z)).above();
            boolean clear = level.getFluidState(ground.below()).isEmpty() && level.noCollision(Things.LOST_HORSE.get().getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(ground)));
            boolean seen = level.clip(new ClipContext(player.getEyePosition(), Vec3.atBottomCenterOf(ground).add(0, 1.4, 0), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
            if (clear && seen) {
                spots.add(new Spot(ground, ground.getY() - player.getY()));
            }
        }
        Optional<BlockPos> best = spots.stream().max(Comparator.comparingDouble(Spot::worth)).map(Spot::at);
        best.ifPresent(at -> {
            Works.spawn(level, Things.LOST_HORSE.get(), Vec3.atBottomCenterOf(at), player.getYRot() + 180, horse -> horse.appear(Mood.SEEKS));
            level.playSound(null, at, SoundEvents.HORSE_AMBIENT, SoundSource.NEUTRAL, 4, 0.8f);
        });
        return best.isPresent();
    }

    public static void call(ServerLevel level, ServerPlayer player, BlockPos fire) {
        Vec3 behind = Vec3.directionFromRotation(0, player.getYHeadRot());
        BlockPos from = BlockPos.containing(Vec3.atBottomCenterOf(fire).add(behind.scale(COMES_BLOCKS)));
        BlockPos at = Land.ground(level, from.getX(), from.getZ()).above();
        Works.spawn(level, Things.LOST_HORSE.get(), Vec3.atBottomCenterOf(at), player.getYRot() + 180, horse -> {
            horse.appear(Mood.COMES);
            horse.fire = fire;
        });
        level.playSound(null, at, SoundEvents.HORSE_AMBIENT, SoundSource.NEUTRAL, 4, 0.9f);
        Talks.narrate(level.getPlayers(other -> other.distanceTo(player) < ALONE_BLOCKS), "horse.wayfarer.finds");
    }
}
