package com.undeadrealm.ballistics;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/**
 * Checks whether a crafting player is allowed to craft a class-exclusive recipe.
 * Any recipe with namespace "undead_realm_ballistics" and path starting with
 * "class/<classname>/" requires the player tag "class_<classname>".
 */
public final class ClassRecipeGate {
    private static final String CLASS_PREFIX = "class/";

    private ClassRecipeGate() {
    }

    public static boolean canPlayerCraft(Player player, ResourceLocation recipeId) {
        if (!BallisticsConfig.ENABLE_CLASS_EXCLUSIVE_RECIPES.get()) return true;
        if (player == null || recipeId == null) return true;
        if (!UndeadRealmBallistics.MOD_ID.equals(recipeId.getNamespace())) return true;

        String path = recipeId.getPath();
        if (!path.startsWith(CLASS_PREFIX)) return true;

        int slash = path.indexOf('/', CLASS_PREFIX.length());
        if (slash <= CLASS_PREFIX.length()) return true;

        String className = path.substring(CLASS_PREFIX.length(), slash);
        return player.getTags().contains("class_" + className);
    }

    public static <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> getRecipeForPlayer(
            RecipeManager manager,
            RecipeType<T> type,
            I input,
            Level level,
            RecipeHolder<T> lastRecipe,
            Player player
    ) {
        Optional<RecipeHolder<T>> direct = manager.getRecipeFor(type, input, level, lastRecipe);
        if (direct.isEmpty() || canPlayerCraft(player, direct.get().id())) {
            return direct;
        }

        // Direct match is locked to another class — fall back to the first matching recipe
        // this player IS allowed to craft (e.g. a vanilla recipe with the same shape).
        List<RecipeHolder<T>> allMatches = manager.getRecipesFor(type, input, level);
        for (RecipeHolder<T> holder : allMatches) {
            if (canPlayerCraft(player, holder.id())) {
                return Optional.of(holder);
            }
        }
        return Optional.empty();
    }
}
