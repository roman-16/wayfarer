package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Patient;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public final class RemedyRecipe extends CustomRecipe {
    private static final int MAKES = 2;
    private static final List<Item> NEEDS = List.of(Items.DANDELION, Items.GLOW_BERRIES, Items.HONEY_BOTTLE);

    public RemedyRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return level instanceof ServerLevel server && Patient.of(server.getServer()).learned() && input.ingredientCount() == NEEDS.size() && NEEDS.stream().allMatch(need -> input.items().stream().filter(stack -> stack.is(need)).count() == 1);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return new ItemStack(Things.REMEDY.get(), MAKES);
    }

    @Override
    public boolean canCraftInDimensions(int wide, int high) {
        return wide * high >= NEEDS.size();
    }

    @Override
    public RecipeSerializer<RemedyRecipe> getSerializer() {
        return Things.REMEDY_RECIPE.get();
    }
}
