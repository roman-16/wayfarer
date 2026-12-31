package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Knight;
import io.github.roman16.wayfarer.people.Rider;
import io.github.roman16.wayfarer.region.Regions;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Burden {
    private static final ResourceLocation SHARDS = Wayfarer.id("shards_carried");

    private Burden() {}

    public static double more(MinecraftServer server) {
        return Regions.carried(server) * Balance.get().trip().strongerPerShard();
    }

    @SubscribeEvent
    static void joins(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob) || !(mob instanceof DrownedKing || mob instanceof Enemy || mob instanceof Knight || mob instanceof OldWolf || mob instanceof Rider)) {
            return;
        }
        double more = more(level.getServer());
        boolean unhurt = mob.getHealth() >= mob.getMaxHealth();
        for (Holder<Attribute> kind : List.of(Attributes.ATTACK_DAMAGE, Attributes.MAX_HEALTH)) {
            AttributeInstance strength = mob.getAttribute(kind);
            if (strength != null) {
                strength.removeModifier(SHARDS);
                if (more > 0) {
                    strength.addPermanentModifier(new AttributeModifier(SHARDS, more, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                }
            }
        }
        if (unhurt) {
            mob.setHealth(mob.getMaxHealth());
        }
    }
}
