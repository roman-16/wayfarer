package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.burned.BurnedTown;
import io.github.roman16.wayfarer.burned.Townspeople;
import io.github.roman16.wayfarer.castle.Castle;
import io.github.roman16.wayfarer.castle.Courtiers;
import io.github.roman16.wayfarer.coast.Coast;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.mountain.Mountains;
import io.github.roman16.wayfarer.people.Acquaintances;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CountingListItem extends Item {
    private static final int A_PAGE = 3;
    private static final int NEAR_PLACE = 400;
    private static final int ROUNDED = 50;
    private static final List<String> WAYS = List.of("s", "sw", "w", "nw", "n", "ne", "e", "se");

    public CountingListItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE));
    }

    public record Opened(List<Component> pages) implements CustomPacketPayload {
        public static final Type<Opened> TYPE = new Type<>(Wayfarer.id("counting_list"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Opened> STREAM_CODEC = ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()).map(Opened::new, Opened::pages);

        @Override
        public Type<Opened> type() {
            return TYPE;
        }
    }

    private record Place(String key, BlockPos at) {}

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer reads) {
            PacketDistributor.sendToPlayer(reads, new Opened(pages(reads)));
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.counting_list.writes").withStyle(ChatFormatting.GRAY));
    }

    static List<Component> pages(ServerPlayer player) {
        List<Component> entries = entries(player);
        List<Component> pages = new ArrayList<>();
        for (int from = 0; from < entries.size(); from += A_PAGE) {
            MutableComponent page = Component.empty();
            entries.subList(from, Math.min(entries.size(), from + A_PAGE)).forEach(page::append);
            pages.add(page);
        }
        return pages;
    }

    static List<Component> entries(ServerPlayer player) {
        MinecraftServer server = player.server;
        Trip trip = Trip.of(server);
        List<Component> entries = new ArrayList<>();
        entries.add(entry(Component.translatable("list.wayfarer.marlies").withStyle(ChatFormatting.STRIKETHROUGH), Component.translatable("list.wayfarer.marlies.seven")));
        entries.add(entry(Component.translatable(trip.said(Nightwalk.NAMED) || trip.said(Company.CALLED) ? "list.wayfarer.wend" : "voice.wayfarer.wayfarer"), lies(player, Component.translatable("list.wayfarer.wend.lies"), Optional.of(trip.begin()))));
        Truth truth = Truth.of(server);
        if (truth.known()) {
            entries.add(entry(truth.name().copy(), Component.translatable("list.wayfarer.dragon.lies")));
        }
        List<Place> places = places(server);
        Acquaintances.of(server).met().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(met -> {
            Optional<BlockPos> at = lives(server, met.getKey(), met.getValue());
            Component where = at.map(place -> where(places, place)).orElse(Component.translatable("list.wayfarer.gone"));
            entries.add(entry(Component.translatable("voice.wayfarer." + met.getKey()), lies(player, where, at)));
        });
        return entries;
    }

    private static Optional<BlockPos> lives(MinecraftServer server, String id, Optional<BlockPos> last) {
        Optional<Who> who = Arrays.stream(Who.values()).filter(each -> each.id().equals(id)).findFirst();
        Mountains mountains = Mountains.of(server);
        if (who.isPresent() && mountains.guest().equals(who)) {
            return mountains.beam();
        }
        if (who.filter(Who::runsAway).isPresent()) {
            return Townspeople.home(server) ? BurnedTown.of(server).place().map(Frame::origin) : Optional.empty();
        }
        if (who.filter(each -> Courtiers.yard(server, each)).isPresent()) {
            return Castle.of(server).place().map(Frame::origin);
        }
        return who.filter(each -> Coast.of(server).adrift(each)).isPresent() ? Optional.empty() : last;
    }

    private static List<Place> places(MinecraftServer server) {
        Trip trip = Trip.of(server);
        return Stream.concat(Regions.all(server).stream().flatMap(region -> region.beam().map(at -> new Place(region.id(), at)).stream()),
                Arrays.stream(Trip.Kind.values()).flatMap(kind -> trip.station(kind).filter(Trip.Station::raised).map(station -> new Place(kind.name().toLowerCase(Locale.ROOT), station.at())).stream())).toList();
    }

    private static double away(BlockPos one, BlockPos other) {
        return Math.hypot(one.getX() - other.getX(), one.getZ() - other.getZ());
    }

    private static Component where(List<Place> places, BlockPos at) {
        return places.stream().filter(place -> away(place.at(), at) < NEAR_PLACE).min(Comparator.comparingDouble(place -> away(place.at(), at))).map(place -> Component.translatable("list.wayfarer.place." + place.key())).orElse(Component.translatable("list.wayfarer.place.road"));
    }

    private static Component lies(ServerPlayer player, Component where, Optional<BlockPos> at) {
        if (at.isEmpty() || player.level().dimension() != Level.OVERWORLD) {
            return where;
        }
        double away = away(player.blockPosition(), at.get());
        if (away < ROUNDED) {
            return where.copy().append("\n").append(Component.translatable("list.wayfarer.here"));
        }
        int way = Math.floorMod(Math.round(Compasses.yaw(player.position(), at.get().getCenter()) / 45), WAYS.size());
        return where.copy().append("\n").append(Component.translatable("list.wayfarer.away", String.format(Locale.ENGLISH, "%,d", Math.round(away / ROUNDED) * ROUNDED), Component.translatable("list.wayfarer.way." + WAYS.get(way))));
    }

    private static Component entry(MutableComponent name, Component lies) {
        return Component.empty().append(name.withStyle(ChatFormatting.BOLD)).append("\n").append(lies).append("\n\n");
    }
}
