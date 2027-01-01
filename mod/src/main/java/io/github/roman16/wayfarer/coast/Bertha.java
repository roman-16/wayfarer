package io.github.roman16.wayfarer.coast;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.trip.Works;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Bertha extends AbstractFish {
    private static final double POND_REACH = 0.7;
    private static final double VILLAGE_REACH = 6;
    private static final double WALL_REACH = 2.5;
    private static final int ALONE_BLOCKS = 32;
    private static final int CHECK_TICKS = 40;
    private static final int CIRCLE_TICKS = 160;
    private static final int COMES = 11200;
    private static final int GOES = 14400;
    private static final int LOOK_BLOCKS = 64;
    private static final int STRAYS_BLOCKS = 24;

    private BlockPos home = BlockPos.ZERO;
    private double reach = WALL_REACH;

    public Bertha(EntityType<? extends Bertha> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createAttributes().add(Attributes.MAX_HEALTH, 20);
    }

    @Override
    protected void registerGoals() {}

    private void stay(BlockPos at, double wide) {
        home = at;
        reach = wide;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        boolean strays = home.equals(BlockPos.ZERO) || !home.closerToCenterThan(position(), STRAYS_BLOCKS);
        if (strays) {
            if (level.getNearestPlayer(this, ALONE_BLOCKS) == null) {
                discard();
            }
            return;
        }
        double angle = Math.PI * 2 * (tickCount % CIRCLE_TICKS) / CIRCLE_TICKS;
        Vec3 to = Vec3.atCenterOf(home).add(Math.cos(angle) * reach, Math.sin(angle * 3) * 0.3, Math.sin(angle) * reach);
        Vec3 way = to.subtract(position());
        if (isInWater()) {
            setDeltaMovement(getDeltaMovement().scale(0.8).add(way.normalize().scale(Math.min(0.05, way.length() * 0.05))));
            float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level() instanceof ServerLevel level) {
            Coast coast = Coast.of(level.getServer());
            if (!coast.drowned() || coast.berthaBack()) {
                return InteractionResult.PASS;
            }
        }
        return player.getItemInHand(hand).is(Items.WATER_BUCKET) || player.getItemInHand(hand).is(Items.BUCKET) ? bucket(player, hand) : InteractionResult.PASS;
    }

    private InteractionResult bucket(Player player, InteractionHand hand) {
        if (!level().isClientSide()) {
            player.playSound(SoundEvents.BUCKET_FILL_FISH, 1, 1);
            level().playSound(null, blockPosition(), SoundEvents.BUCKET_FILL_FISH, getSoundSource(), 1, 1);
            ItemStack caught = getBucketItemStack();
            ItemStack held = player.getItemInHand(hand);
            held.shrink(1);
            if (held.isEmpty()) {
                player.setItemInHand(hand, caught);
            } else if (!player.getInventory().add(caught)) {
                player.drop(caught, false);
            }
            discard();
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    public ItemStack getBucketItemStack() {
        return new ItemStack(Things.BERTHA_BUCKET.get());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount);
    }

    @Override
    protected SoundEvent getFlopSound() {
        return SoundEvents.SALMON_FLOP;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("home", NbtUtils.writeBlockPos(home));
        tag.putDouble("reach", reach);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        home = NbtUtils.readBlockPos(tag, "home").orElse(BlockPos.ZERO);
        reach = tag.getDouble("reach");
    }

    static Optional<Bertha> near(ServerLevel level) {
        return Coast.of(level.getServer()).hollow().flatMap(hollow -> level.getEntitiesOfClass(Bertha.class, new AABB(hollow.middle()).inflate(LOOK_BLOCKS), Bertha::isAlive).stream().findFirst());
    }

    static BlockPos byTheWall(Hollow hollow) {
        Direction side = hollow.gate().getClockWise();
        return hollow.middle().relative(side, (int) hollow.wall(side) + 4).relative(hollow.gate(), 2).above(3);
    }

    static void release(ServerLevel level, Coast coast) {
        coast.pond().ifPresent(pond -> put(level, pond, POND_REACH));
    }

    private static void put(ServerLevel level, BlockPos at, double wide) {
        Works.spawn(level, Things.BERTHA.get(), Vec3.atCenterOf(at), 0, bertha -> bertha.stay(at, wide));
    }

    @SubscribeEvent
    static void comes(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Coast coast = Coast.of(server);
        ServerLevel level = server.overworld();
        if (server.getTickCount() % CHECK_TICKS != 0 || !coast.made() || coast.falling() || coast.hollow().filter(hollow -> level.areEntitiesLoaded(ChunkPos.asLong(hollow.middle())) && level.isPositionEntityTicking(hollow.middle())).isEmpty()) {
            return;
        }
        Hollow hollow = coast.hollow().get();
        Optional<Bertha> here = near(level);
        if (coast.berthaBack()) {
            BlockPos pond = coast.pond().orElse(hollow.middle());
            List<Bertha> kept = level.isPositionEntityTicking(pond) ? level.getEntitiesOfClass(Bertha.class, new AABB(pond).inflate(ALONE_BLOCKS)) : List.of();
            if (level.isPositionEntityTicking(pond) && kept.isEmpty() && !level.getFluidState(pond).isEmpty()) {
                release(level, coast);
            }
            return;
        }
        long time = Rounds.time(level);
        boolean evening = time > COMES && time < GOES;
        BlockPos at = coast.drowned() ? hollow.middle().above(5) : byTheWall(hollow);
        if (here.isEmpty() && (coast.drowned() || evening) && !level.getFluidState(at).isEmpty() && !carried(server)) {
            put(level, at, coast.drowned() ? VILLAGE_REACH : WALL_REACH);
        } else if (!coast.drowned() && !evening) {
            here.filter(bertha -> level.getNearestPlayer(bertha, ALONE_BLOCKS) == null).ifPresent(Bertha::discard);
        } else if (coast.drowned()) {
            here.filter(bertha -> !bertha.home.equals(at)).ifPresent(bertha -> bertha.stay(at, VILLAGE_REACH));
        }
    }

    private static boolean carried(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream().anyMatch(player -> player.getInventory().contains(stack -> stack.is(Things.BERTHA_BUCKET.get())));
    }
}
