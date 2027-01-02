package io.github.roman16.wayfarer.trip;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.end.LastFight;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Compasses {
    private static final int CHECK_TICKS = 20;
    private static final float IN_SIGHT = 0.25f;
    static final int GLANCE_BLOCKS = 64;
    private static final int[] GLANCES = {5, 15, 25, 40, 60};

    private Compasses() {}

    public record Bearing(String beam, int colour, float yaw) {
        public static final Codec<Bearing> CODEC = RecordCodecBuilder.create(instance -> instance.group(Codec.STRING.fieldOf("beam").forGetter(Bearing::beam),
                Codec.INT.fieldOf("colour").forGetter(Bearing::colour), Codec.FLOAT.fieldOf("yaw").forGetter(Bearing::yaw)).apply(instance, Bearing::new));
        public static final StreamCodec<ByteBuf, Bearing> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Bearing::beam, ByteBufCodecs.INT, Bearing::colour,
                ByteBufCodecs.FLOAT, Bearing::yaw, Bearing::new);

        public BlockPos ahead(Vec3 from) {
            return BlockPos.containing(from.add(Vec3.directionFromRotation(0, yaw).scale(Balance.get().beam().compassFarBlocks())));
        }
    }

    public static float yaw(Vec3 from, Vec3 to) {
        return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    static Optional<String> kept(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            Bearing bearing = player.getInventory().getItem(slot).get(Things.BEARING.get());
            if (bearing != null) {
                return Optional.of(bearing.beam());
            }
        }
        return Optional.empty();
    }

    public static void point(ServerPlayer player, String what, int colour, BlockPos to) {
        Bearing bearing = new Bearing(what, colour, yaw(player.position(), Vec3.atCenterOf(to)));
        ItemStack compass = player.getInventory().items.stream().filter(stack -> stack.is(Items.COMPASS)).findFirst().orElseGet(() -> {
            ItemStack given = new ItemStack(Items.COMPASS);
            if (!player.getInventory().add(given)) {
                player.drop(given, false);
            }
            return player.getInventory().items.stream().filter(stack -> stack.is(Items.COMPASS)).findFirst().orElse(given);
        });
        compass.set(Things.BEARING.get(), bearing);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1, 1.3f);
    }

    static Optional<Bearing> sight(ServerPlayer player, List<Beams.Beam> beams) {
        Level level = player.level();
        if (level.dimension() != Level.OVERWORLD || Beams.strength(level, level.getDayTime(), Beams.glass(player)) < IN_SIGHT) {
            return Optional.empty();
        }
        return beams.stream().filter(beam -> !beam.ninth()).map(beam -> new Bearing(beam.id(), beam.colour(), yaw(player.position(), Vec3.atCenterOf(beam.at()))))
                .filter(bearing -> off(player, bearing) <= Balance.get().beam().compassDegrees() && open(level, player.getEyePosition(), bearing.yaw()) > 0)
                .min(Comparator.comparingDouble(bearing -> off(player, bearing)));
    }

    static double open(Level level, Vec3 eye, float yaw) {
        return IntStream.of(GLANCES).mapToObj(up -> eye.add(Vec3.directionFromRotation(-up, yaw).scale(GLANCE_BLOCKS)))
                .mapToInt(to -> level.clip(new ClipContext(eye, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS ? 1 : 0)
                .average().orElse(0);
    }

    private static float off(ServerPlayer player, Bearing bearing) {
        return Mth.degreesDifferenceAbs(player.getYRot(), bearing.yaw());
    }

    @SubscribeEvent
    static void use(PlayerInteractEvent.RightClickItem event) {
        if (!event.getItemStack().is(Items.COMPASS)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Optional<Bearing> bearing = sight(player, Beams.open(player.server));
        if (bearing.isEmpty()) {
            player.displayClientMessage(Component.translatable("compass.wayfarer.none"), true);
            return;
        }
        ItemStack held = event.getItemStack();
        ItemStack marked = held.getCount() == 1 ? held : held.split(1);
        marked.set(Things.BEARING.get(), bearing.get());
        if (marked != held && !player.getInventory().add(marked)) {
            player.drop(marked, false);
        }
        player.displayClientMessage(Component.translatable("compass.wayfarer.set",
                Component.translatable("beam.wayfarer." + bearing.get().beam()).withColor(bearing.get().colour())), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1, 1);
    }

    @SubscribeEvent
    static void forget(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % CHECK_TICKS != 0) {
            return;
        }
        List<Beams.Beam> open = Beams.open(player.server);
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            Bearing bearing = stack.get(Things.BEARING.get());
            if (bearing != null && open.stream().noneMatch(beam -> beam.id().equals(bearing.beam())) && !(bearing.beam().equals(Fever.HEALER) && Fever.leads(player.server)) && !(bearing.beam().equals(LastFight.WOOD) && LastFight.leads()) && !Asking.leads(player, bearing)) {
                stack.remove(Things.BEARING.get());
            }
        }
    }
}
