package io.github.roman16.wayfarer.people;

import io.github.roman16.wayfarer.burned.Townspeople;
import io.github.roman16.wayfarer.castle.Courtiers;
import io.github.roman16.wayfarer.coast.Speech;
import io.github.roman16.wayfarer.desert.Singers;
import io.github.roman16.wayfarer.jungle.Revels;
import io.github.roman16.wayfarer.mountain.Guests;
import io.github.roman16.wayfarer.mountain.Librarian;
import io.github.roman16.wayfarer.snow.Tales;
import io.github.roman16.wayfarer.trip.Counting;
import io.github.roman16.wayfarer.trip.Evenings;
import io.github.roman16.wayfarer.trip.Fever;
import io.github.roman16.wayfarer.trip.Nightwalk;
import io.github.roman16.wayfarer.trip.OldWoman;
import io.github.roman16.wayfarer.trip.Players;
import io.github.roman16.wayfarer.trip.Runaways;
import io.github.roman16.wayfarer.trip.Scenes;
import io.github.roman16.wayfarer.village.Mayor;
import io.github.roman16.wayfarer.village.Merchant;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class Person extends PathfinderMob {
    private static final EntityDataAccessor<String> POSTURE = SynchedEntityData.defineId(Person.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> WHO = SynchedEntityData.defineId(Person.class, EntityDataSerializers.STRING);
    public static final float SMALL = 0.72f;
    private static final double BACK = 0.34;
    private static final double HANGS = 1;
    private static final double LEAVE_PACE = 1.1;
    private static final double RUN_PACE = 1.5;
    private static final int LEAVE_BLOCKS = 16;
    private static final int LEAVE_TICKS = 40;
    private static final int UNSEEN_BLOCKS = 40;
    private static final float LOOK_BLOCKS = 8;
    private static final float LOOK_DEGREES = 30;

    private boolean leaving;
    private boolean frightened;
    private Vec3 away = new Vec3(1, 0, 0);

    public enum Posture {
        DEAD,
        DYING,
        NAPPING,
        SITTING,
        STANDING
    }

    public enum Who {
        BAKER,
        BARD,
        BELL_RINGER,
        BOATBUILDER,
        CANDLE_WOMAN,
        CANVAS_MAN,
        CAPTAIN,
        CARPENTER,
        CHILD,
        COOK,
        COUNTING_MAN,
        DESERTER,
        DRUMMER,
        DYER,
        ELDEST,
        EMBROIDERER,
        FATHER,
        FIDDLER,
        FISHERMAN,
        FISHERWOMAN,
        FLAG_CHILD,
        FLOUR_WOMAN,
        FLOWER_GIRL,
        FROG,
        GARDENER,
        GATEKEEPER,
        GIRL,
        GUEST_BAKER,
        GUEST_FARMER,
        GUEST_GRANDMOTHER,
        GUEST_MILLER,
        GUEST_SHEPHERD,
        HEALER,
        INNKEEPER,
        KNIGHT_PLAYER,
        LEADING_LADY,
        LIBRARIAN,
        LORD,
        MAYOR,
        MEASURER,
        MERCHANT,
        MIDDLE_ONE,
        MOTHER,
        NEIGHBOUR,
        NET_MENDER,
        NEW_BAKER,
        NEW_LORD,
        OLDER_TWIN,
        OLD_FRIEND,
        OLD_SINGER,
        OLD_SLOTH,
        OLD_WOMAN,
        PAGE,
        QUILT_WOMAN,
        ROOFER,
        ROPE_CHILD,
        SEAMSTRESS,
        SEEKER,
        SICK_CHILD,
        SICK_PLAYER,
        SINGER,
        SNOW_BOY,
        SNOW_GIRL,
        SOUP_WOMAN,
        STEWARD,
        STRANGER,
        WATCHER,
        WAYFARER,
        WOODCUTTER,
        YOUNGER_TWIN,
        YOUNGEST;

        private static final Set<Who> BURNED_OUT = EnumSet.of(BELL_RINGER, CANVAS_MAN, CARPENTER, FLAG_CHILD, FLOUR_WOMAN, QUILT_WOMAN, SEAMSTRESS);
        private static final Set<Who> COURTIERS = EnumSet.of(BAKER, CANDLE_WOMAN, DYER, FIDDLER, FLOWER_GIRL, GATEKEEPER, INNKEEPER, LORD, NEW_BAKER, NEW_LORD, PAGE, ROOFER, STEWARD);
        private static final Set<Who> FEVERED = EnumSet.of(HEALER, MOTHER, SICK_CHILD);
        private static final Set<Who> FISHERS = EnumSet.of(BOATBUILDER, CHILD, COOK, FISHERMAN, FISHERWOMAN, MEASURER, NET_MENDER, OLDER_TWIN, YOUNGER_TWIN);
        private static final Set<Who> FROST_FOLK = EnumSet.of(EMBROIDERER, GARDENER, SEEKER, SNOW_BOY, SNOW_GIRL, SOUP_WOMAN, WOODCUTTER);
        private static final Set<Who> PLAYERS = EnumSet.of(BARD, KNIGHT_PLAYER, LEADING_LADY, SICK_PLAYER);
        private static final Set<Who> REVELLERS = EnumSet.of(CAPTAIN, FROG, OLD_SLOTH, ROPE_CHILD, WATCHER);
        private static final Set<Who> SINGERS = EnumSet.of(DRUMMER, FATHER, GIRL, OLD_SINGER, SINGER);

        public boolean child() {
            return this == CHILD || this == FLAG_CHILD || this == FLOWER_GIRL || this == GIRL || this == PAGE || this == ROPE_CHILD || this == SICK_CHILD || this == SNOW_BOY || this == SNOW_GIRL || runsAway();
        }

        public boolean courts() {
            return COURTIERS.contains(this);
        }

        public boolean embroiders() {
            return FROST_FOLK.contains(this);
        }

        public boolean fevered() {
            return FEVERED.contains(this);
        }

        public boolean fishes() {
            return FISHERS.contains(this);
        }

        public boolean guest() {
            return name().startsWith("GUEST");
        }

        public boolean masked() {
            return this != CAPTAIN && REVELLERS.contains(this);
        }

        public boolean plays() {
            return PLAYERS.contains(this);
        }

        public boolean rebuilds() {
            return BURNED_OUT.contains(this);
        }

        public boolean revels() {
            return REVELLERS.contains(this);
        }

        public boolean runsAway() {
            return this == ELDEST || this == MIDDLE_ONE || this == YOUNGEST;
        }

        public boolean sings() {
            return SINGERS.contains(this);
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public Person(EntityType<? extends Person> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        if (getNavigation() instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
        }
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.FOLLOW_RANGE, 48).add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(POSTURE, Posture.STANDING.name());
        builder.define(WHO, Who.STRANGER.name());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, LOOK_BLOCKS, 1) {
            @Override
            public boolean canUse() {
                return posture() != Posture.DEAD && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return posture() != Posture.DEAD && super.canContinueToUse();
            }
        });
    }

    public Who who() {
        return Who.valueOf(entityData.get(WHO));
    }

    public void who(Who who) {
        entityData.set(WHO, who.name());
    }

    public Posture posture() {
        return Posture.valueOf(entityData.get(POSTURE));
    }

    public void posture(Posture posture) {
        entityData.set(POSTURE, posture.name());
    }

    private boolean untouchable() {
        return who() == Who.COUNTING_MAN || who() == Who.LIBRARIAN || who() == Who.MAYOR || who() == Who.MERCHANT || who() == Who.NEIGHBOUR || who() == Who.OLD_FRIEND || who() == Who.OLD_WOMAN || who() == Who.WAYFARER || level() instanceof ServerLevel level && Guests.hosted(level, this) || who().courts() || who().embroiders() || who().fevered() || who().fishes() || who().rebuilds() || who().sings() || who().revels() || who().runsAway() || who().plays() || who().guest();
    }

    public void watch(Player player) {
        getLookControl().setLookAt(player, LOOK_DEGREES, LOOK_DEGREES);
    }

    @Override
    public boolean shouldBeSaved() {
        return who() != Who.WATCHER && super.shouldBeSaved();
    }

    public boolean leaving() {
        return leaving;
    }

    public void leave(Vec3 towards, boolean running) {
        if (level() instanceof ServerLevel level) {
            Acquaintances.goes(level.getServer(), this);
        }
        leaving = true;
        frightened = running;
        away = new Vec3(towards.x, 0, towards.z).normalize();
        posture(Posture.STANDING);
        getNavigation().stop();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel level && !leaving && tickCount % Acquaintances.LOOKS_TICKS == 0) {
            Acquaintances.moves(level.getServer(), this);
        }
        if (level().isClientSide() || !leaving) {
            return;
        }
        if (level().getNearestPlayer(this, UNSEEN_BLOCKS) == null) {
            if (getVehicle() instanceof Mob horse) {
                horse.discard();
            }
            discard();
        } else if (tickCount % LEAVE_TICKS == 0 || getNavigation().isDone()) {
            Vec3 to = position().add(away.scale(LEAVE_BLOCKS));
            getNavigation().moveTo(to.x, to.y, to.z, frightened ? RUN_PACE : LEAVE_PACE);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer visitor && !leaving && !Guests.greets(this, visitor)) {
            switch (who()) {
                case BELL_RINGER, CANVAS_MAN, CARPENTER, FLAG_CHILD, FLOUR_WOMAN, QUILT_WOMAN, SEAMSTRESS -> Townspeople.greet(this, visitor);
                case BAKER, CANDLE_WOMAN, DYER, FIDDLER, FLOWER_GIRL, GATEKEEPER, INNKEEPER, LORD, NEW_BAKER, NEW_LORD, PAGE, ROOFER, STEWARD -> Courtiers.greet(this, visitor);
                case CAPTAIN, FROG, OLD_SLOTH, ROPE_CHILD, WATCHER -> Revels.greet(this, visitor);
                case COUNTING_MAN, NEIGHBOUR -> Counting.greet(this, visitor);
                case DESERTER, STRANGER -> Scenes.greet(this, visitor);
                case ELDEST, MIDDLE_ONE, YOUNGEST -> Runaways.greet(this, visitor);
                case EMBROIDERER, GARDENER, SEEKER, SNOW_BOY, SNOW_GIRL, SOUP_WOMAN, WOODCUTTER -> Tales.greet(this, visitor);
                case HEALER, MOTHER, SICK_CHILD -> Fever.greet(this, visitor);
                case LIBRARIAN -> Librarian.greet(this, visitor);
                case MAYOR -> Mayor.greet(this, visitor);
                case MERCHANT -> Merchant.greet(this, visitor);
                case OLD_FRIEND -> Nightwalk.greet(this, visitor);
                case OLD_WOMAN -> OldWoman.greet(this, visitor);
                case WAYFARER -> Evenings.offered(this, visitor);
                case BOATBUILDER, CHILD, COOK, FISHERMAN, FISHERWOMAN, MEASURER, NET_MENDER, OLDER_TWIN, YOUNGER_TWIN -> Speech.greet(this, visitor);
                case DRUMMER, FATHER, GIRL, OLD_SINGER, SINGER -> Singers.greet(this, visitor);
                case BARD, GUEST_BAKER, GUEST_FARMER, GUEST_GRANDMOTHER, GUEST_MILLER, GUEST_SHEPHERD, KNIGHT_PLAYER, LEADING_LADY, SICK_PLAYER -> Players.greet(this, visitor);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions usual = super.getDefaultDimensions(pose);
        return who().child() ? usual.scale(SMALL) : usual;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (WHO.equals(data)) {
            refreshDimensions();
        }
    }

    @Override
    public Vec3 getVehicleAttachmentPoint(Entity carrier) {
        if (!(carrier instanceof Player player)) {
            return super.getVehicleAttachmentPoint(carrier);
        }
        return Vec3.directionFromRotation(0, player.yBodyRot).scale(BACK).add(0, HANGS, 0);
    }

    @Override
    public void rideTick() {
        super.rideTick();
        if (getVehicle() instanceof Player player) {
            setYRot(player.yBodyRot);
            setYBodyRot(player.yBodyRot);
            setYHeadRot(player.yBodyRot);
        }
    }

    @Override
    public boolean isPushable() {
        return !untouchable() && super.isPushable();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (who() == Who.STRANGER && source.getEntity() instanceof Player player && !untouchable()) {
            if (!level().isClientSide() && !leaving) {
                leave(position().subtract(player.position()), true);
            }
            return false;
        }
        if (untouchable() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (who() == Who.OLD_WOMAN && level() instanceof ServerLevel level && source.getEntity() instanceof Player) {
                OldWoman.struck(level, this);
            }
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && who() == Who.DESERTER && level() instanceof ServerLevel level) {
            Scenes.manGone(level);
        }
        super.remove(reason);
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("voice.wayfarer." + who().id());
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("leaving", leaving);
        tag.putDouble("away_x", away.x);
        tag.putDouble("away_z", away.z);
        tag.putString("posture", posture().name());
        tag.putString("who", who().name());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        leaving = tag.getBoolean("leaving");
        away = new Vec3(tag.getDouble("away_x"), 0, tag.getDouble("away_z"));
        if (tag.contains("who")) {
            posture(Posture.valueOf(tag.getString("posture")));
            who(Who.valueOf(tag.getString("who")));
        }
    }
}
