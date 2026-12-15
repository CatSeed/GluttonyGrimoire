package com.catseed.gluttonygrimoire;

import com.mojang.logging.LogUtils;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.food.FoodData;

record FoodLimits(int hunger, int saturation) {
    private static final FoodLimits VANILLA = new FoodLimits(FoodConstants.MAX_FOOD, (int) FoodConstants.MAX_SATURATION);
    private static boolean requiresPlayer;

    static FoodLimits detect() {
        // 1.21.1 has no cap getter. Let the installed eating rules clamp a detached instance.
        if (requiresPlayer) return VANILLA;
        try {
            var probe = new FoodData();
            probe.setFoodLevel(0);
            probe.setSaturation(0);
            probe.eat(Short.MAX_VALUE, FoodConstants.FOOD_SATURATION_MAX);
            return new FoodLimits(probe.getFoodLevel(), Math.round(probe.getSaturationLevel()));
        } catch (NullPointerException | IllegalStateException ex) {
            requiresPlayer = true;
            LogUtils.getLogger().warn("Cannot inspect food limits without a player, using vanilla limits", ex);
            return VANILLA;
        }
    }

    int restore(FoodData food, int available) {
        int before = food.getFoodLevel();
        if (before < hunger) food.setFoodLevel(before + Math.min(hunger - before, available));
        int spent = Math.clamp((long) food.getFoodLevel() - before, 0, available);
        float current = food.getSaturationLevel();
        int limit = Math.min(saturation, food.getFoodLevel());
        if (spent == available || current >= limit) return spent;
        food.setSaturation(Math.min(limit, current + (available - spent)));
        int cost = (int) Math.ceil(food.getSaturationLevel() - current);
        return spent + Math.clamp(cost, 0, available - spent);
    }
}
