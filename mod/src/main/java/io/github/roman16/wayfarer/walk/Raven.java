package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Raven extends PathfinderMob implements FlyingAnimal {
    private static final EntityDataAccessor<Boolean> PERCHED = SynchedEntityData.defineId(Raven.class, EntityDataSerializers.BOOLEAN);
    private static final double FAR_BLOCKS = 40;
    private static final double NEAR_BLOCKS = 5;
    private static final double PACE = 1.3;
    private static final int CAW_BLOCKS = 24;
    private static final int CAW_TICKS = 400;
    private static final int CHECK_TICKS = 20;
    private static final int HEARD_BLOCKS = 7;

    private final Map<UUID, Integer> warned = new HashMap<>();
    private Optional<UUID> friend = Optional.empty();
    public float flap;
    public float flapBefore;

    public Raven(EntityType<? extends Raven> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 10, false);
        setPersistenceRequired();
        setInvulnerable(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.FLYING_SPEED, 0.6).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.MAX_HEALTH, 8);
    }

    public void perch() {
        entityData.set(PERCHED, true);
        setNoGravity(true);
    }

    public void join(ServerPlayer player) {
        entityData.set(PERCHED, false);
        setNoGravity(false);
        friend = Optional.of(player.getUUID());
        Trip.of(player.server).say("raven");
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PERCHED, false);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation flies = new FlyingPathNavigation(this, level);
        flies.setCanFloat(true);
        flies.setCanPassDoors(true);
        return flies;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, CAW_BLOCKS));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean isFlying() {
        return !onGround() && !entityData.get(PERCHED);
    }

    private Optional<ServerPlayer> friend(ServerLevel level) {
        return friend.map(id -> level.getServer().getPlayerList().getPlayer(id)).filter(player -> player.level() == level && player.isAlive() && !player.isSpectator());
    }

    @Override
    public void aiStep() {
        super.aiStep();
        flapBefore = flap;
        flap += isFlying() ? 1.1f : 0;
        if (!onGround() && getDeltaMovement().y < 0 && !isNoGravity()) {
            setDeltaMovement(getDeltaMovement().multiply(1, 0.6, 1));
        }
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (entityData.get(PERCHED)) {
            Player near = level.getNearestPlayer(this, HEARD_BLOCKS);
            if (near instanceof ServerPlayer player && !player.isSpectator() && !Talks.about(this) && !Trip.of(level.getServer()).said("raven")) {
                speak(level, player);
            }
            return;
        }
        friend(level).ifPresent(player -> {
            follow(player);
            if (tickCount % CHECK_TICKS == 0) {
                warn(level, player);
            }
        });
    }

    private void speak(ServerLevel level, ServerPlayer player) {
        playSound(Things.RAVEN_CAWS.get(), 1, 1);
        Talk talk = Talk.with(this).say(Voice.RAVEN, "raven.wayfarer.hungry").say(Voice.RAVEN, "raven.wayfarer.looking").then(() -> join(player));
        if (Trip.of(level.getServer()).said("voice.first")) {
            talk.say(Voice.WAYFARER, "voice.wayfarer.bird");
        }
        Talks.start(talk.say(Voice.NARRATOR, "raven.wayfarer.comes"));
    }

    private void follow(ServerPlayer player) {
        double away = distanceTo(player);
        if (away > FAR_BLOCKS) {
            Vec3 behind = player.position().subtract(player.getLookAngle().multiply(1, 0, 1).normalize().scale(3)).add(0, 3, 0);
            if (level().noCollision(this, getBoundingBox().move(behind.subtract(position())))) {
                teleportTo(behind.x, behind.y, behind.z);
            }
        } else if (away > NEAR_BLOCKS && (getNavigation().isDone() || tickCount % CHECK_TICKS == 0)) {
            Vec3 aside = new Vec3(Math.sin(tickCount * 0.02), 0, Math.cos(tickCount * 0.02)).scale(2);
            getNavigation().moveTo(player.getX() + aside.x, player.getEyeY() + 0.6, player.getZ() + aside.z, PACE);
        }
    }

    private void warn(ServerLevel level, ServerPlayer player) {
        warned.values().removeIf(until -> until < tickCount);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(CAW_BLOCKS), mob -> mob.isAlive() && (mob instanceof Enemy || mob instanceof OldWolf))) {
            if (!warned.containsKey(mob.getUUID()) && (mob instanceof OldWolf || mob.hasLineOfSight(player))) {
                boolean silent = !warned.isEmpty();
                warned.put(mob.getUUID(), tickCount + CAW_TICKS);
                getLookControl().setLookAt(mob);
                if (!silent) {
                    playSound(Things.RAVEN_CAWS.get(), 2, 0.9f + getRandom().nextFloat() * 0.2f);
                }
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer caller && !entityData.get(PERCHED)) {
            join(caller);
            playSound(Things.RAVEN_CAWS.get(), 1, 1.2f);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos at) {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        friend.ifPresent(id -> tag.putUUID("friend", id));
        tag.putBoolean("perched", entityData.get(PERCHED));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        friend = tag.hasUUID("friend") ? Optional.of(tag.getUUID("friend")) : Optional.empty();
        if (tag.getBoolean("perched")) {
            perch();
        }
    }

    @SubscribeEvent
    static void finds(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (server.getTickCount() % (CHECK_TICKS * 5) != 0 || !trip.said("raven") || server.getPlayerCount() == 0) {
            return;
        }
        ServerLevel level = server.overworld();
        List<Raven> ravens = new ArrayList<>();
        level.getEntities().getAll().forEach(entity -> {
            if (entity instanceof Raven raven && raven.isAlive()) {
                ravens.add(raven);
            }
        });
        ravens.stream().skip(1).forEach(Entity::discard);
        boolean flies = ravens.stream().findFirst().filter(raven -> raven.friend.map(id -> server.getPlayerList().getPlayer(id)).filter(player -> player.level() != level || player.distanceTo(raven) < FAR_BLOCKS * 2).isPresent()).isPresent();
        if (!flies) {
            level.getPlayers(player -> player.isAlive() && !player.isSpectator()).stream().filter(player -> ravens.isEmpty() || ravens.getFirst().friend.filter(player.getUUID()::equals).isPresent()).findFirst()
                    .or(() -> level.getPlayers(player -> player.isAlive() && !player.isSpectator()).stream().findFirst()).ifPresent(player -> {
                        ravens.forEach(Entity::discard);
                        Works.spawn(level, Things.RAVEN.get(), player.position().add(0, 6, 0), 0, raven -> raven.friend = Optional.of(player.getUUID()));
                    });
        }
    }
}
