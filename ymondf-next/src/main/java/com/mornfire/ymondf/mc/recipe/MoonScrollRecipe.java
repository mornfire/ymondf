package com.mornfire.ymondf.mc.recipe;

import com.mornfire.ymondf.content.fragment.FragmentArticle;
import com.mornfire.ymondf.content.fragment.FragmentLibrary;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.registry.ModDataComponents;
import com.mornfire.ymondf.mc.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MoonScrollRecipe extends CustomRecipe {
    private static final int FIRST_SOURCE = 1;
    private static final int LAST_SOURCE = 12;
    private static final int RESULT_BASE = 96;
    private static final Logger LOG = LoggerFactory.getLogger(ModId.MOD_ID);

    public MoonScrollRecipe() {
        this(CraftingBookCategory.MISC);
    }

    public MoonScrollRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        boolean dial = false;
        int fragments = 0;
        int used = 0;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            used++;
            if (stack.is(ModItems.MOON_PHASE_DISC.get())) {
                if (dial) {
                    return false;
                }
                dial = true;
            } else if (stack.is(ModItems.FRAGMENT.get())) {
                if (sourceNumber(stack) == 0) {
                    return false;
                }
                fragments++;
            } else {
                return false;
            }
        }
        return used == 2 && dial && fragments == 1;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (!stack.is(ModItems.FRAGMENT.get())) {
                continue;
            }
            int source = sourceNumber(stack);
            if (source == 0) {
                continue;
            }
            int number = RESULT_BASE + source;
            FragmentLibrary library = YmondfMod.services().get(FragmentLibrary.class);
            FragmentArticle article = library.byNumber(number).orElse(null);
            if (article == null) {

                LOG.warn("[ymondf] 残页合成本：编号 {} 不存在（来源 {}），本次合成取消", number, source);
                return ItemStack.EMPTY;
            }
            ItemStack result = new ItemStack(ModItems.FRAGMENT.get());
            result.set(ModDataComponents.FRAGMENT_NUMBER.get(), number);
            result.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(article.texture()));
            return result;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.is(ModItems.MOON_PHASE_DISC.get())) {
                remaining.set(slot, stack.copyWithCount(1));
            }
        }
        return remaining;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.MOON_SCROLL.get();
    }

    private static int sourceNumber(ItemStack stack) {
        Integer number = stack.get(ModDataComponents.FRAGMENT_NUMBER.get());
        if (number == null) {
            return 0;
        }
        return number >= FIRST_SOURCE && number <= LAST_SOURCE ? number : 0;
    }
}
