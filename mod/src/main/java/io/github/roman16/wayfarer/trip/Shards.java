package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.town.Escape;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.town.Lamps;
import io.github.roman16.wayfarer.town.ShardItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Shards {
    private static final int CHECK_TICKS = 10;
    private static final int SEEN_BLOCKS = 10;

    private Shards() {}

    static void take(ServerLevel level, BlockPos at, Player by) {
        MinecraftServer server = level.getServer();
        Forest forest = Forest.of(server);
        if (forest.shard() == Forest.Shard.TAKEN) {
            return;
        }
        forest.take();
        forest.home().flatMap(home -> OldWoman.at(level, home)).ifPresent(Talks::stop);
        level.removeBlock(at, false);
        ItemStack held = by.getMainHandItem();
        by.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.SHARD_IN_HAND.get()));
        if (!held.isEmpty() && !by.getInventory().add(held)) {
            by.drop(held, false);
        }
        DustParticleOptions dust = new DustParticleOptions(Vec3.fromRGB24(Balance.get().beam().colour()).toVector3f(), 1.5f);
        level.sendParticles(dust, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 64, 0.4, 0.7, 0.4, 0.1);
        level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2, 0.6f);
        level.playSound(null, at, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.5f, 0.8f);
        Lamps.goOut();
        Escape.begin(level);
        Beams.show(server);
        forest.show(server);
        Talks.narrate(server, "town.wayfarer.lamps");
    }

    static void leave(ServerLevel level) {
        Forest forest = Forest.of(level.getServer());
        if (forest.shard() == Forest.Shard.OPEN) {
            forest.leave(level.getDayTime());
            Beams.show(level.getServer());
            forest.show(level.getServer());
        }
    }

    static boolean carries(ServerPlayer player) {
        return player.getInventory().contains(ShardItem::in);
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 0) {
            return;
        }
        ServerLevel level = server.overworld();
        Forest forest = Forest.of(server);
        Company.speak(server);
        if (forest.shard() == Forest.Shard.TAKEN && !forest.gift() && level.getPlayers(player -> player.isAlive() && carries(player) && !forest.seen().dark(player.blockPosition())).size() > 0) {
            forest.give();
            forest.show(server);
        } else if (!forest.done() && !forest.shardSeen()) {
            forest.site().filter(site -> level.getNearestPlayer(site.shard().getX(), site.shard().getY(), site.shard().getZ(), SEEN_BLOCKS, false) != null).ifPresent(site -> forest.seeShard());
        }
    }
}
