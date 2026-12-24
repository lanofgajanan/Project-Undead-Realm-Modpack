package com.undeadrealm.ballistics.mixin;

import com.undeadrealm.ballistics.ClassRecipeGate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Optional;

/**
 * Server-side recipe gate on CraftingMenu.slotChangedCraftingGrid.
 * Redirects RecipeManager.getRecipeFor so class-exclusive cheaper recipes
 * (undead_realm_ballistics:class/<name>/*) only resolve for players with tag class_<name>.
 */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuMixin {
    @Redirect(
            method = "slotChangedCraftingGrid",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/crafting/RecipeHolder;)Ljava/util/Optional;"
            )
    )
    private static <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> urb$filterClassRecipes(
            RecipeManager manager,
            RecipeType<T> type,
            I input,
            Level level,
            RecipeHolder<T> lastRecipe,
            AbstractContainerMenu menu,
            Level levelParam,
            Player player,
            CraftingContainer craftSlots,
            ResultContainer resultSlots,
            RecipeHolder<?> hintParam
    ) {
        return ClassRecipeGate.getRecipeForPlayer(manager, type, input, level, lastRecipe, player);
    }
}
