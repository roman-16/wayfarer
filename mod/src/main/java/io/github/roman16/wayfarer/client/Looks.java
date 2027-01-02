package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.desert.Inside;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.town.Flames;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.RuneStoneBlock;
import io.github.roman16.wayfarer.trip.StoneCircle;
import io.github.roman16.wayfarer.walk.HerBowItem;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CompassItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionTransitionScreenEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
final class Looks {
    private static final int DARK_RUNE = 0x3E3F42;
    private static final int NEEDLE = 1;
    private static final int PLAIN = -1;

    private Looks() {}

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemProperties.register(Items.COMPASS, ResourceLocation.withDefaultNamespace("angle"), new CompassItemPropertyFunction((level, stack, entity) -> {
                Compasses.Bearing bearing = stack.get(Things.BEARING.get());
                if (StoneCircle.inMiddle(entity)) {
                    return null;
                }
                if (bearing == null && BeamLights.overMe()) {
                    return null;
                }
                if (bearing != null) {
                    return GlobalPos.of(level.dimension(), bearing.ahead(entity.position()));
                }
                LodestoneTracker lodestone = stack.get(DataComponents.LODESTONE_TRACKER);
                return lodestone != null ? lodestone.target().orElse(null) : CompassItem.getSpawnPosition(level);
            }));
            ItemProperties.register(Items.COMPASS, Wayfarer.id("bearing"), (stack, level, entity, seed) -> stack.has(Things.BEARING.get()) ? 1 : 0);
            for (Item flame : List.of(Items.LANTERN, Items.SOUL_LANTERN, Items.SOUL_TORCH, Items.TORCH)) {
                ItemProperties.register(flame, Wayfarer.id("cold"), (stack, level, entity, seed) -> holder(entity).filter(Flames::cold).isPresent() ? 1 : 0);
            }
            ItemProperties.register(Things.HER_BOW.get(), ResourceLocation.withDefaultNamespace("pull"), (stack, level, entity, seed) -> entity == null || entity.getUseItem() != stack ? 0 : HerBowItem.drawn(stack.getUseDuration(entity) - entity.getUseItemRemainingTicks()));
            ItemProperties.register(Things.HER_BOW.get(), ResourceLocation.withDefaultNamespace("pulling"), (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1 : 0);
            ItemProperties.register(Things.HER_ROD.get(), ResourceLocation.withDefaultNamespace("cast"),
                    (stack, level, entity, seed) -> entity instanceof Player player && player.fishing != null && (player.getMainHandItem() == stack || player.getOffhandItem() == stack && !player.getMainHandItem().is(stack.getItem())) ? 1 : 0);
            ItemProperties.register(Things.SHORT_BLADE.get(), ResourceLocation.withDefaultNamespace("blocking"), (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1 : 0);
            ItemProperties.register(Things.STILL_SHIELD.get(), ResourceLocation.withDefaultNamespace("blocking"), (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1 : 0);
            ItemProperties.register(Things.DIGGERS_LAMP_ITEM.get(), Wayfarer.id("out"), (stack, level, entity, seed) -> holder(entity).filter(holder -> HeldLight.lamp(holder) > 0).isPresent() ? 0 : 1);
        });
    }

    private static Optional<LivingEntity> holder(LivingEntity entity) {
        return Optional.ofNullable(entity == null ? Minecraft.getInstance().player : entity);
    }

    @SubscribeEvent
    static void colours(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> {
            Compasses.Bearing bearing = stack.get(Things.BEARING.get());
            return layer == NEEDLE && bearing != null ? 0xFF000000 | bearing.colour() : PLAIN;
        }, Items.COMPASS);
    }

    @SubscribeEvent
    static void runes(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, at, layer) -> state.getValue(RuneStoneBlock.LIT) ? RuneStoneBlock.colour(state) : DARK_RUNE, Things.RUNE_STONE.get());
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Things.BERTHA.get(), BerthaRenderer::new);
        event.registerEntityRenderer(Things.BOAR_KING.get(), BoarKingRenderer::new);
        event.registerEntityRenderer(Things.DROWNED_KING.get(), DrownedKingRenderer::new);
        event.registerEntityRenderer(Things.FLOWN_DRAGON.get(), FlownDragonRenderer::new);
        event.registerEntityRenderer(Things.GREAT_BELL.get(), GreatBellRenderer::new);
        event.registerEntityRenderer(Things.HOOK.get(), HookRenderer::new);
        event.registerEntityRenderer(Things.KNIGHT.get(), KnightRenderer::new);
        event.registerEntityRenderer(Things.LAST_DRAGON.get(), LastDragonRenderer::new);
        event.registerEntityRenderer(Things.LOST_HORSE.get(), LostHorseRenderer::new);
        event.registerEntityRenderer(Things.NEAR_DRAGON.get(), NearDragonRenderer::new);
        event.registerEntityRenderer(Things.OLD_WOLF.get(), OldWolfRenderer::new);
        event.registerEntityRenderer(Things.PASSING_DRAGON.get(), PassingDragonRenderer::new);
        event.registerEntityRenderer(Things.PERSON.get(), context -> {
            FolkRenderer<Person> folk = new FolkRenderer<>(context, person -> Wayfarer.id("textures/entity/" + MaskLayer.skin(person) + (person.isSleeping() || person.posture() == Person.Posture.NAPPING ? "_asleep" : "") + ".png"), Person::posture, person -> person.who().child() ? Person.SMALL : 1);
            folk.addLayer(new MaskLayer(folk));
            return folk;
        });
        event.registerEntityRenderer(Things.RAVEN.get(), RavenRenderer::new);
        event.registerEntityRenderer(Things.REFLECTION.get(), ReflectionRenderer::new);
        event.registerEntityRenderer(Things.RIDER.get(), context -> new FolkRenderer<>(context, rider -> Wayfarer.id("textures/entity/rider_" + rider.look() + ".png"), rider -> rider.sits() ? Person.Posture.SITTING : Person.Posture.STANDING, rider -> 1f));
        event.registerEntityRenderer(Things.ROPE.get(), RopeRenderer::new);
        event.registerEntityRenderer(Things.SAND_WORM.get(), SandWormRenderer::new);
        event.registerEntityRenderer(Things.SCORCH.get(), ScorchRenderer::new);
        event.registerEntityRenderer(Things.DUELIST.get(), DuelistRenderer::new);
        event.registerEntityRenderer(Things.SISTER.get(), SisterRenderer::new);
        event.registerEntityRenderer(Things.STONE_GIANT.get(), StoneGiantRenderer::new);
        event.registerEntityRenderer(Things.TREE_ARCHER.get(), TreeArcherRenderer::new);
        event.registerBlockEntityRenderer(Things.WIND_FLAG_CLOTH.get(), WindFlagRenderer::new);
    }

    @SubscribeEvent
    static void shapes(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(GreatBellRenderer.LAYER, GreatBellRenderer::layer);
    }

    @SubscribeEvent
    static void cloaks(EntityRenderersEvent.AddLayers event) {
        event.getSkins().forEach(skin -> {
            if (event.getSkin(skin) instanceof PlayerRenderer player) {
                player.addLayer(new CloakLayer(player));
            }
        });
    }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerBelowAll(Wayfarer.id("telescope"), Stargazing::render);
        event.registerAbove(VanillaGuiLayers.SUBTITLE_OVERLAY, Wayfarer.id("subtitles"), Subtitles::render);
        event.registerBelow(Wayfarer.id("subtitles"), Wayfarer.id("darkness"), Darkness::render);
    }

    @SubscribeEvent
    static void passages(RegisterDimensionTransitionScreenEvent event) {
        event.registerIncomingEffect(Inside.LEVEL, Darkness.Passage::new);
        event.registerOutgoingEffect(Inside.LEVEL, Darkness.Passage::new);
    }
}
