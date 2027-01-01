package io.github.roman16.wayfarer.snow;

import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Company;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;

public final class Notes {
    static final int LAST = 4;
    static final int WHY = 3;
    private static final String HIS = "wends_notes";
    private static final String NOTE = "snow.note.";
    private static final int HEARD_BLOCKS = 16;

    private Notes() {}

    static boolean his(ItemStack stack) {
        return stack.is(Items.WRITTEN_BOOK) && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(HIS);
    }

    static boolean read(Trip trip, int note) {
        return trip.said(NOTE + note);
    }

    static boolean any(Trip trip) {
        return IntStream.range(0, Tarn.FIRES).anyMatch(note -> note > 0 && read(trip, note));
    }

    static boolean carries(ServerPlayer player) {
        return player.getInventory().contains(Notes::his);
    }

    static boolean give(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (his(player.getInventory().getItem(slot))) {
                player.getInventory().setItem(slot, ItemStack.EMPTY);
                return true;
            }
        }
        return false;
    }

    private static ItemStack bound(Trip trip) {
        List<Filterable<Component>> pages = IntStream.range(0, Tarn.FIRES).filter(note -> read(trip, note)).mapToObj(note -> Filterable.passThrough((Component) Component.translatable("note.wayfarer." + note))).toList();
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag his = new CompoundTag();
        his.putBoolean(HIS, true);
        book.set(DataComponents.CUSTOM_DATA, CustomData.of(his));
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Notes"), "", 0, pages, true));
        book.set(DataComponents.ITEM_NAME, Component.translatable("item.wayfarer.wends_notes"));
        return book;
    }

    static int which(Tarn tarn, BlockPos at) {
        return IntStream.range(0, Tarn.FIRES).boxed().min(Comparator.comparingDouble(fire -> tarn.fire(fire).distSqr(at))).orElseThrow();
    }

    static void take(ServerPlayer player, BlockPos at) {
        ServerLevel level = player.serverLevel();
        Optional<Tarn> tarn = Snow.of(player.server).tarn();
        if (tarn.isEmpty()) {
            return;
        }
        Trip trip = Trip.of(player.server);
        int note = which(tarn.get(), at);
        trip.say(NOTE + note);
        level.removeBlock(at, false);
        level.playSound(null, at, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 1);
        give(player);
        ItemStack book = bound(trip);
        if (!player.getInventory().add(book)) {
            player.drop(book, false);
        }
        Talk talk = Talk.at(level, at, HEARD_BLOCKS).say(Voice.NOTE, "note.wayfarer." + note);
        if (note == WHY && trip.said(Company.FIRST)) {
            talk.say(Voice.WAYFARER, "voice.wayfarer.afraid");
        }
        Talks.start(talk);
    }
}
