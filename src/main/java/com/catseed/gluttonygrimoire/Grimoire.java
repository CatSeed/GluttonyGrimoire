package com.catseed.gluttonygrimoire;

import static com.catseed.gluttonygrimoire.GluttonyGrimoire.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

final class Grimoire {
    static final int SECONDS = 10;
    static final int MAX_LEVEL = 32767;
    static final List<Cost> COSTS = List.of(new Cost(Items.FEATHER, 4), new Cost(Items.LEATHER, 3),
            new Cost(Items.RABBIT_HIDE, 1));

    record Cost(Item item, int count) {
        int owned(Inventory inventory) {
            int total = 0;
            for (ItemStack stack : inventory.items) {
                if (stack.is(item)) total += stack.getCount();
            }
            return total;
        }

        private void consume(Inventory inventory) {
            int remaining = count;
            for (ItemStack stack : inventory.items) {
                if (!stack.is(item)) continue;
                int take = Math.min(stack.getCount(), remaining);
                stack.shrink(take);
                remaining -= take;
                if (remaining == 0) break;
            }
        }
    }

    static int level(ItemStack book) {
        return book.getOrDefault(LEVEL.get(), 0);
    }

    static int capacity(int level) {
        return 1000 + 100 * level;
    }

    static int value(ItemStack book) {
        return Math.clamp(book.getOrDefault(VALUE.get(), 0), 0, capacity(level(book)));
    }

    static boolean canUpgrade(Inventory inventory) {
        return COSTS.stream().allMatch(cost -> cost.owned(inventory) >= cost.count());
    }

    static boolean upgrade(Inventory inventory, ItemStack book) {
        int next = level(book) + 1;
        if (next > MAX_LEVEL || !canUpgrade(inventory)) return false;
        int stored = value(book);
        book.set(LEVEL.get(), next);
        if (stored != value(book)) book.set(VALUE.get(), stored);
        for (Cost cost : COSTS) cost.consume(inventory);
        inventory.setChanged();
        return true;
    }

    record Serving(int points, boolean reusable, FoodProperties food) {
        static final Serving NONE = new Serving(0, false, null);
    }

    // Match only the eleven registered items. The cookie mod is optional.
    private static final Map<ResourceLocation, Serving> COOKIES = IntStream.rangeClosed(0, 10).boxed()
            .collect(Collectors.toUnmodifiableMap(
                    level -> ResourceLocation.fromNamespaceAndPath("infinitemagiccookie", "cookie_" + level),
                    level -> new Serving(10 + level, true, null)));

    static Serving serving(ItemStack stack, Player player) {
        if (stack.isEmpty() || stack.is(BOOK.get())) return Serving.NONE;
        Serving cookie = COOKIES.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (cookie != null) return cookie;

        FoodProperties food = stack.getFoodProperties(player);
        if (stack.is(Items.CAKE)) return new Serving(17, false, food);
        if (food == null || !Float.isFinite(food.saturation())) return Serving.NONE;
        int points = Math.clamp((long) food.nutrition() + Math.round(food.saturation()), 0, Integer.MAX_VALUE);
        return new Serving(points, false, food);
    }

    record Meal(int consumed, int gain) {
        static final Meal NONE = new Meal(0, 0);
    }

    static Meal feed(Inventory inventory, ItemStack book, int index, boolean all) {
        ItemStack stack = inventory.items.get(index);
        Serving serving = serving(stack, inventory.player);
        int stored = value(book);
        int room = capacity(level(book)) - stored;
        if (serving.points() <= 0 || room <= 0) return Meal.NONE;
        int count = all && !serving.reusable()
                ? Math.min(stack.getCount(), Math.ceilDiv(room, serving.points())) : 1;
        int gain = (int) Math.min(room, (long) count * serving.points());
        int consumed = serving.reusable() ? 0 : count;
        ItemStack container = stack.is(Items.HONEY_BOTTLE) ? new ItemStack(Items.GLASS_BOTTLE)
                : serving.food() == null ? ItemStack.EMPTY : serving.food().usingConvertsTo().orElse(ItemStack.EMPTY);
        if (consumed > 0) stack.shrink(consumed);
        book.set(VALUE.get(), stored + gain);
        if (!container.isEmpty()) {
            ItemStack returns = container.copyWithCount(consumed);
            if (stack.isEmpty()) {
                inventory.items.set(index, returns.split(returns.getMaxStackSize()));
            }
            if (!returns.isEmpty()) inventory.placeItemBackInInventory(returns, false);
        }
        inventory.setChanged();
        return new Meal(consumed, gain);
    }

    static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide && player.tickCount % (20 * SECONDS) == 0
                && player.isAlive() && !player.isSpectator()) {
            recover(player);
        }
    }

    static void recover(Player player) {
        var food = player.getFoodData();
        int hunger = food.getFoodLevel();
        float saturation = food.getSaturationLevel();
        int missing = Math.max(0, FoodConstants.MAX_FOOD - hunger);
        if (missing == 0 && saturation >= FoodConstants.MAX_SATURATION) return;
        Inventory inventory = player.getInventory();
        for (int i = 0; i <= Inventory.INVENTORY_SIZE; i++) {
            ItemStack book = i == Inventory.INVENTORY_SIZE ? player.getOffhandItem() : inventory.items.get(i);
            if (!book.is(BOOK.get())) continue;
            int available = value(book);
            if (available == 0) continue;
            int restore = Math.min(missing, available);
            float limit = Math.min(FoodConstants.MAX_SATURATION, hunger + restore);
            float fill = Math.min(Math.max(0, limit - saturation), available - restore);
            int cost = restore + (int) Math.ceil(fill);
            if (cost == 0) return;
            food.setFoodLevel(hunger + restore);
            food.setSaturation(saturation + fill);
            book.set(VALUE.get(), available - cost);
            inventory.setChanged();
            return;
        }
    }
}
