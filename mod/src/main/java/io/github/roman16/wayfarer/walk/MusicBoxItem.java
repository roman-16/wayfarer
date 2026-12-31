package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class MusicBoxItem extends Item {
    private static final int[] TUNE = {12, -1, 16, 19, -1, 17, 16, -1, 14, -1, 12, 14, -1, 16, -1, -1, 9, -1, 12, 16, -1, 14, 12, -1, 11, -1, 7, 11, -1, 12, -1, -1};
    private static final int NOTE_TICKS = 5;
    private static final int OCTAVE = 12;
    private static final Map<UUID, Playing> playing = new HashMap<>();

    public MusicBoxItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE));
    }

    private record Playing(long from, long until) {}

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            play(server, player);
        }
        player.getCooldowns().addCooldown(this, Balance.get().musicBox().restTicks());
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide());
    }

    public static boolean plays(Player player) {
        return playing.containsKey(player.getUUID());
    }

    static void play(ServerLevel level, Player player) {
        playing.put(player.getUUID(), new Playing(level.getGameTime(), level.getGameTime() + Balance.get().musicBox().playTicks()));
        soothe(level, player);
    }

    private static boolean calms(Entity mob) {
        return mob instanceof Mob && (mob instanceof Enemy || mob instanceof Animal || mob instanceof NeutralMob) && !mob.getType().is(Tags.EntityTypes.BOSSES);
    }

    private static void soothe(ServerLevel level, Player player) {
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(Balance.get().musicBox().calmBlocks()), MusicBoxItem::calms)) {
            if (mob.getTarget() != null) {
                mob.setTarget(null);
                mob.getNavigation().stop();
            }
            mob.getLookControl().setLookAt(player);
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        playing.entrySet().removeIf(entry -> {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || !player.isAlive() || player.serverLevel().getGameTime() >= entry.getValue().until()) {
                return true;
            }
            long since = player.serverLevel().getGameTime() - entry.getValue().from();
            if (since % NOTE_TICKS == 0) {
                note(player, (int) (since / NOTE_TICKS));
            }
            if (since % (NOTE_TICKS * 2) == 0) {
                soothe(player.serverLevel(), player);
            }
            return false;
        });
    }

    private static void note(ServerPlayer player, int count) {
        int note = TUNE[count % TUNE.length];
        ServerLevel level = player.serverLevel();
        if (note >= 0) {
            level.playSound(null, player.blockPosition(), Things.MUSIC_BOX_PLAYS.get(), SoundSource.PLAYERS, 1.2f, (float) Math.pow(2, (note - OCTAVE) / (double) OCTAVE));
            level.sendParticles(ParticleTypes.NOTE, player.getX(), player.getEyeY() + 0.5, player.getZ(), 0, note / 24.0, 0, 0, 1);
        }
    }

    @SubscribeEvent
    static void calmed(LivingChangeTargetEvent event) {
        LivingEntity wanted = event.getNewAboutToBeSetTarget();
        if (wanted != null && !playing.isEmpty() && calms(event.getEntity()) && event.getEntity().level() instanceof ServerLevel level
                && playing.keySet().stream().map(level::getPlayerByUUID).anyMatch(player -> player != null && player.distanceTo(event.getEntity()) < Balance.get().musicBox().calmBlocks())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void strikes(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof Player player && calms(event.getEntity())) {
            playing.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        playing.clear();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.music_box.calms").withStyle(ChatFormatting.GRAY));
    }
}
