package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.region.ShardItem;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Shards;
import io.github.roman16.wayfarer.walk.LostHorse;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Price {
    private static final int HORSE_BLOCKS = 72;
    private static final int THINGS = 3;
    private static final int TICKS_A_SPAN = 160;
    private static final int CENTIMETRES_A_USE = 1600;
    private static final TagKey<Item> HOMES = TagKey.create(Registries.ITEM, Wayfarer.id("homes"));
    private static final String FLOWERS = "wayfarer.given_horse";
    private static final String GIVEN = "wayfarer.given";
    private static final String WORN = "wayfarer_worn";

    private Price() {}

    record Dear(UUID owner, Component name, ItemStack stack, Optional<UUID> horse, long used) {}

    private static long worn(ServerPlayer player, Item item) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(WORN).getInt(BuiltInRegistries.ITEM.getKey(item).toString());
    }

    @SubscribeEvent
    static void wear(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % TICKS_A_SPAN != 0 || player.isSpectator()) {
            return;
        }
        Set<Item> items = new HashSet<>();
        player.getArmorSlots().forEach(stack -> items.add(stack.getItem()));
        items.add(player.getOffhandItem().getItem());
        if (player.getInventory().contains(stack -> stack.is(Things.HALF_STONE_ITEM.get()))) {
            items.add(Things.HALF_STONE_ITEM.get());
        }
        items.remove(Items.AIR);
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag worn = kept.getCompound(WORN);
        items.forEach(item -> worn.putInt(BuiltInRegistries.ITEM.getKey(item).toString(), worn.getInt(BuiltInRegistries.ITEM.getKey(item).toString()) + 1));
        kept.put(WORN, worn);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }

    private static boolean dear(ItemStack stack) {
        return !stack.isEmpty() && !(stack.getItem() instanceof ShardItem) && !(stack.getItem() instanceof RopeItem) && !stack.is(HOMES);
    }

    private static Stream<ItemStack> owned(ServerPlayer player) {
        return IntStream.range(0, player.getInventory().getContainerSize()).mapToObj(player.getInventory()::getItem);
    }

    private static int own(ItemStack stack) {
        return (stack.has(DataComponents.CUSTOM_NAME) ? 2 : 0) + (stack.isEnchanted() ? 1 : 0);
    }

    static List<Dear> dearest(ServerLevel level, Grounds grounds) {
        List<Dear> things = new ArrayList<>();
        List<Dear> spare = new ArrayList<>();
        for (ServerPlayer player : Course.players(level, grounds, HORSE_BLOCKS)) {
            Map<Item, ItemStack> best = new LinkedHashMap<>();
            owned(player).filter(Price::dear).forEach(stack -> best.merge(stack.getItem(), stack, (one, other) -> own(other) > own(one) ? other : one));
            best.forEach((item, stack) -> (stack.getMaxStackSize() == 1 ? things : spare)
                    .add(new Dear(player.getUUID(), stack.getHoverName(), stack.copy(), Optional.empty(), player.getStats().getValue(Stats.ITEM_USED, item) + worn(player, item))));
            horse(level, grounds, player).ifPresent(horse -> things.add(new Dear(player.getUUID(), horse.getDisplayName(), ItemStack.EMPTY, Optional.of(horse.getUUID()),
                    player.getStats().getValue(Stats.CUSTOM, Stats.HORSE_ONE_CM) / CENTIMETRES_A_USE)));
        }
        List<Dear> found = new ArrayList<>(things.stream().sorted(Comparator.comparingLong(Dear::used).reversed()).limit(THINGS).toList());
        spare.stream().sorted(Comparator.comparingLong(Dear::used).reversed()).limit(THINGS - found.size()).forEach(found::add);
        return found;
    }

    private static Optional<AbstractHorse> horse(ServerLevel level, Grounds grounds, ServerPlayer player) {
        return level.getEntitiesOfClass(AbstractHorse.class, new AABB(grounds.base()).inflate(HORSE_BLOCKS), horse -> horse.isAlive() && horse.isTamed() && player.getUUID().equals(horse.getOwnerUUID())).stream()
                .max(Comparator.comparing((AbstractHorse horse) -> horse instanceof LostHorse).thenComparing(horse -> -horse.distanceToSqr(player)));
    }

    static void ask(ServerLevel level, Jungle jungle, Grounds grounds, Person sloth, Talk talk) {
        List<Dear> things = dearest(level, grounds);
        if (things.isEmpty()) {
            Revels.says(talk, Who.OLD_SLOTH, "empty");
            return;
        }
        boolean horse = things.stream().anyMatch(thing -> thing.horse().isPresent());
        Revels.says(talk, Who.OLD_SLOTH, things.size() < THINGS ? "that" : horse ? "horse" : "these");
        Revels.says(talk, Who.OLD_SLOTH, "hurt");
        List<Answer> answers = new ArrayList<>();
        for (Dear thing : things) {
            boolean alone = Course.players(level, grounds, HORSE_BLOCKS).size() == 1;
            Component name = alone ? thing.name() : Component.translatable("old_sloth.wayfarer.ask.whose", thing.name(), owner(level, thing).map(ServerPlayer::getDisplayName).orElse(Component.empty()));
            answers.add(new Answer(name, () -> chosen(level, jungle, grounds, sloth, talk, thing)));
        }
        answers.add(new Answer("old_sloth.wayfarer.ask.keep", () -> Revels.says(talk, Who.OLD_SLOTH, "keep").then(() -> Shards.leave(level.getServer(), jungle))));
        answers.add(new Answer("old_sloth.wayfarer.ask.wait", () -> Revels.says(talk, Who.OLD_SLOTH, "wait")));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private static Optional<ServerPlayer> owner(ServerLevel level, Dear thing) {
        return Optional.ofNullable(level.getServer().getPlayerList().getPlayer(thing.owner())).filter(player -> player.level() == level && player.isAlive());
    }

    private static void chosen(ServerLevel level, Jungle jungle, Grounds grounds, Person sloth, Talk talk, Dear thing) {
        Runnable gives = () -> {
            if (jungle.taken() || !take(level, jungle, grounds, thing)) {
                Revels.says(talk, Who.OLD_SLOTH, "gone");
                return;
            }
            won(level, jungle, grounds, talk, thing);
        };
        if (Course.players(level, grounds, HORSE_BLOCKS).size() == 1) {
            gives.run();
            return;
        }
        Revels.says(talk, Who.OLD_SLOTH, "everyone", thing.name()).agree(new Answer("old_sloth.wayfarer.ask.agree", gives), new Answer("old_sloth.wayfarer.ask.never", () -> ask(level, jungle, grounds, sloth, talk)));
    }

    private static boolean take(ServerLevel level, Jungle jungle, Grounds grounds, Dear thing) {
        Optional<ServerPlayer> owner = owner(level, thing);
        if (owner.isEmpty()) {
            return false;
        }
        CompoundTag given = new CompoundTag();
        given.putUUID("owner", thing.owner());
        if (thing.horse().isPresent()) {
            if (!(level.getEntity(thing.horse().get()) instanceof AbstractHorse horse) || !horse.isAlive()) {
                return false;
            }
            horse.ejectPassengers();
            horse.dropLeash(true, true);
            CompoundTag saved = new CompoundTag();
            horse.save(saved);
            given.put("horse", saved);
            BlockPos post = grounds.side(0).at(0, 0, Grounds.EDGE + 12);
            Vec3 at = Vec3.atBottomCenterOf(Land.ground(level, post.getX(), post.getZ()).above());
            horse.teleportTo(at.x, at.y, at.z);
            horse.addTag(FLOWERS);
        } else {
            ItemStack stack = owned(owner.get()).filter(each -> dear(each) && each.is(thing.stack().getItem())).max(Comparator.comparing((ItemStack each) -> ItemStack.isSameItemSameComponents(each, thing.stack())).thenComparing(Price::own)).orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) {
                return false;
            }
            given.put("item", stack.copyWithCount(1).save(level.registryAccess()));
            shows(level, grounds, stack.split(1));
        }
        jungle.put(given);
        return true;
    }

    private static void shows(ServerLevel level, Grounds grounds, ItemStack stack) {
        Display.ItemDisplay display = EntityType.ITEM_DISPLAY.create(level);
        CompoundTag tag = new CompoundTag();
        tag.put("item", stack.save(level.registryAccess()));
        tag.putString("item_display", "ground");
        tag.putString("billboard", "vertical");
        display.load(tag);
        display.setPos(Vec3.atCenterOf(grounds.shard()));
        display.addTag(GIVEN);
        level.addFreshEntity(display);
    }

    private static void won(ServerLevel level, Jungle jungle, Grounds grounds, Talk talk, Dear thing) {
        ServerPlayer winner = level.getPlayers(player -> player.isAlive() && !player.isSpectator() && grounds.onTop(player.position())).stream().min(Comparator.comparingDouble(player -> player.distanceToSqr(Vec3.atCenterOf(grounds.shard()))))
                .or(() -> owner(level, thing)).orElseThrow();
        Shards.grab(level, grounds.shard(), winner, jungle, Things.JUNGLE_SHARD_IN_HAND.get());
        jungle.give();
        jungle.show(level.getServer());
        Crowd.feel(level, grounds, Crowd.Mood.CHEERS);
        for (int room = 0; room < Grounds.ROOMS; room++) {
            Vec3 at = grounds.at(room, 0, Grounds.TOP + 2, 9);
            level.addFreshEntity(new FireworkRocketEntity(level, at.x, at.y, at.z, rocket(room)));
        }
        Revels.says(talk, Who.OLD_SLOTH, "won", thing.name());
    }

    private static ItemStack rocket(int each) {
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        int[] colours = {0xE0B13A, 0xB5382F, 0x2F8F86, 0xE6DFCC};
        rocket.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(new FireworkExplosion(FireworkExplosion.Shape.LARGE_BALL, IntList.of(colours[each % colours.length]), IntList.of(Balance.get().beam().jungleColour()), true, true))));
        return rocket;
    }

    public static void touch(ServerLevel level, BlockPos at, Player by) {
        if (by instanceof ServerPlayer player) {
            Jungle jungle = Jungle.of(level.getServer());
            jungle.seeShard();
            jungle.grounds().flatMap(grounds -> Folk.find(level, grounds, Who.OLD_SLOTH)).ifPresent(sloth -> Revels.greet(sloth, player));
        }
    }

    static void carryHome(ServerLevel level, Jungle jungle, Grounds grounds) {
        AABB around = new AABB(grounds.base()).inflate(HORSE_BLOCKS);
        level.getEntities((Entity) null, around, Price::stays).forEach(Entity::discard);
    }

    static boolean stays(Entity entity) {
        return entity.getTags().contains(GIVEN) || entity.getTags().contains(FLOWERS);
    }

    @SubscribeEvent
    static void rides(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget().getTags().contains(FLOWERS)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent
    static void hits(LivingIncomingDamageEvent event) {
        if (event.getEntity().getTags().contains(FLOWERS) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }
}
