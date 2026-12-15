package com.catseed.gluttonygrimoire;

import static com.catseed.gluttonygrimoire.GluttonyGrimoire.*;
import static net.minecraft.core.component.DataComponents.*;
import static net.minecraft.world.InteractionHand.*;

import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ID)
@PrefixGameTestTemplate(false)
public final class BookGameTests {
    private static BookMenu open(Player player, InteractionHand hand) {
        player.setItemInHand(hand, BOOK.toStack());
        var menu = new BookMenu(1, player.getInventory(), hand);
        player.containerMenu = menu;
        return menu;
    }

    private static void stock(Inventory inventory) {
        inventory.items.set(3, new ItemStack(Items.FEATHER, 2));
        inventory.items.set(4, new ItemStack(Items.FEATHER, 6));
        inventory.items.set(5, new ItemStack(Items.LEATHER, 6));
        inventory.items.set(6, new ItemStack(Items.RABBIT_HIDE, 2));
    }

    @GameTest(template = "empty")
    public static void recipeAndTab(GameTestHelper test) {
        var world = test.getLevel();
        var tab = TAB.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(world.enabledFeatures(), false, world.registryAccess()));
        var output = List.copyOf(tab.getDisplayItems());
        test.assertValueEqual(output.size(), 1, "creative tab");
        var input = CraftingInput.of(3, 2, List.of(new ItemStack(Items.MUTTON), new ItemStack(Items.BOOK),
                ItemStack.EMPTY, new ItemStack(Items.BEEF), new ItemStack(Items.CHICKEN), new ItemStack(Items.COD)));
        var recipe = world.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, world).orElseThrow();
        var book = recipe.value().assemble(input, world.registryAccess());
        test.assertTrue(ItemStack.matches(book, output.getFirst()) && book.getMaxStackSize() == 1, "crafted book");
        test.assertFalse(world.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .containsKey(ResourceLocation.fromNamespaceAndPath(ID, "gluttony")), "unexpected enchantment");
        test.assertTrue(Grimoire.level(book) == 0 && !book.hasFoil(), "new book");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void valuesAndContainers(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var menu = open(player, MAIN_HAND);
        var items = menu.inventory.items;
        var foods = List.of(Items.APPLE, Items.BREAD, Items.COOKED_BEEF, Items.GOLDEN_CARROT, Items.ROTTEN_FLESH,
                Items.CAKE, Items.MUSHROOM_STEW, Items.RABBIT_STEW, Items.BEETROOT_SOUP, Items.SUSPICIOUS_STEW, Items.HONEY_BOTTLE);
        int[] values = {6, 11, 21, 20, 5, 17, 13, 22, 13, 13, 7};
        int expected = 0;
        for (int i = 0; i < foods.size(); i++) {
            items.set(9, new ItemStack(foods.get(i)));
            menu.clickMenuButton(player, menu.button(9));
            expected += values[i];
            test.assertValueEqual(Grimoire.value(menu.book()), expected, "value for " + foods.get(i));
            if (i >= 6) test.assertTrue(items.get(9).is(i == 10 ? Items.GLASS_BOTTLE : Items.BOWL), "container");
        }
        var custom = new ItemStack(Items.PAPER, 3);
        custom.set(FOOD, new FoodProperties.Builder().nutrition(5).saturationModifier(0.25F).usingConvertsTo(Items.BOWL).build());
        custom.set(CUSTOM_NAME, Component.literal("pastry"));
        items.set(10, custom);
        menu.clickMenuButton(player, menu.button(10));
        test.assertValueEqual(Grimoire.value(menu.book()), expected + 8, "custom food");
        test.assertValueEqual(custom.getCount(), 2, "single");
        test.assertTrue(custom.has(CUSTOM_NAME) && custom.has(FOOD), "remaining components");
        test.assertValueEqual(menu.inventory.countItem(Items.BOWL), 1, "partial container");
        var cake = new ItemStack(Items.CAKE);
        cake.set(FOOD, custom.get(FOOD));
        items.set(11, cake);
        menu.clickMenuButton(player, menu.button(11));
        test.assertValueEqual(menu.gain.get(), 17, "cake value");
        test.assertTrue(items.get(11).is(Items.BOWL), "custom cake container");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void cookieConsumption(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var menu = open(player, MAIN_HAND);
        var items = menu.inventory.items;
        var ordinary = new ItemStack(Items.COOKIE, 2);
        ordinary.set(CUSTOM_NAME, Component.literal("Infinite Magic Cookie"));
        items.set(9, ordinary);
        menu.clickMenuButton(player, menu.button(9));
        test.assertValueEqual(ordinary.getCount(), 1, "renamed vanilla cookie");
        test.assertValueEqual(menu.result.get(), 1, "consumed one cookie");

        if (ModList.get().isLoaded("infinitemagiccookie")) {
            for (int level = 0; level <= 10; level++) {
                var id = ResourceLocation.fromNamespaceAndPath("infinitemagiccookie", "cookie_" + level);
                var cookie = new ItemStack(BuiltInRegistries.ITEM.getOptional(id).orElseThrow());
                cookie.set(CUSTOM_NAME, Component.literal("kept"));
                var original = cookie.copy();
                items.set(9, cookie);
                test.assertValueEqual(Grimoire.serving(cookie, player).points(), 10 + level, "preview " + id);
                for (int action : new int[]{9, Inventory.INVENTORY_SIZE + 9}) {
                    int before = Grimoire.value(menu.book());
                    int button = menu.button(action);
                    test.assertTrue(menu.clickMenuButton(player, button), "feed " + id);
                    test.assertFalse(menu.clickMenuButton(player, button), "replayed " + id);
                    test.assertValueEqual(Grimoire.value(menu.book()), before + 10 + level, "value " + id);
                    test.assertValueEqual(menu.result.get(), BookMenu.REUSED, "consumption " + id);
                    test.assertTrue(items.get(9) == cookie && ItemStack.matches(cookie, original), "preserve " + id);
                }
            }
            var last = items.get(9).copy();
            var creative = test.makeMockPlayer(GameType.CREATIVE);
            var offhand = open(creative, OFF_HAND);
            offhand.inventory.items.set(9, last.copy());
            offhand.clickMenuButton(creative, offhand.button(Inventory.INVENTORY_SIZE + 9));
            test.assertValueEqual(Grimoire.value(offhand.book()), 20, "creative feed");
            test.assertTrue(ItemStack.matches(offhand.inventory.items.get(9), last), "creative cookie");

            menu.book().set(VALUE.get(), 997);
            menu.clickMenuButton(player, menu.button(9));
            test.assertValueEqual(menu.gain.get(), 3, "partial gain");
            menu.clickMenuButton(player, menu.button(9));
            test.assertValueEqual(menu.gain.get(), 0, "full book");
            test.assertValueEqual(Grimoire.value(menu.book()), 1000, "capacity");
            test.assertTrue(ItemStack.matches(items.get(9), last), "cookie at capacity");
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void capacityAndReplay(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.CREATIVE);
        var menu = open(player, OFF_HAND);
        var book = menu.book();
        book.set(VALUE.get(), 992);
        var food = new ItemStack(Items.HONEY_BOTTLE, 16);
        menu.inventory.items.set(0, food);
        int action = menu.button(Inventory.INVENTORY_SIZE);
        test.assertTrue(menu.clickMenuButton(player, action), "offhand action");
        test.assertFalse(menu.clickMenuButton(player, action), "replayed");
        menu.clickMenuButton(player, menu.button(0));
        test.assertValueEqual(Grimoire.value(book), 1000, "capacity");
        test.assertValueEqual(food.getCount(), 14, "only consume what fits");
        test.assertValueEqual(menu.inventory.countItem(Items.GLASS_BOTTLE), 2, "bottles");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void upgradeAndPersistence(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var menu = open(player, MAIN_HAND);
        var book = menu.book();
        var registry = player.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var mending = registry.getHolderOrThrow(Enchantments.MENDING);
        book.enchant(mending, 1);
        book.set(LEVEL.get(), 254);
        book.set(CUSTOM_NAME, Component.literal("kept"));
        book.set(VALUE.get(), 23000);
        stock(menu.inventory);
        var items = menu.inventory.items;
        items.set(6, ItemStack.EMPTY);
        menu.clickMenuButton(player, menu.button(BookMenu.UPGRADE));
        test.assertValueEqual(menu.inventory.countItem(Items.FEATHER), 8, "partial charge");
        items.set(6, new ItemStack(Items.RABBIT_HIDE, 2));
        for (int i = 255; i <= 256; i++) {
            int action = menu.button(BookMenu.UPGRADE);
            menu.clickMenuButton(player, action);
            test.assertFalse(menu.clickMenuButton(player, action), "replayed upgrade");
            test.assertValueEqual(Grimoire.level(book), i, "level");
            test.assertValueEqual(menu.inventory.countItem(Items.FEATHER), (256 - i) * 4, "feathers");
        }
        var decoded = ItemStack.parse(player.registryAccess(), book.save(player.registryAccess())).orElseThrow();
        test.assertTrue(ItemStack.matches(book, decoded) && decoded.getTagEnchantments().getLevel(mending) == 1
                && decoded.has(CUSTOM_NAME) && Grimoire.value(decoded) == 23000, "round trip");
        book.set(LEVEL.get(), Grimoire.MAX_LEVEL - 1);
        stock(menu.inventory);
        menu.clickMenuButton(player, menu.button(BookMenu.UPGRADE));
        menu.clickMenuButton(player, menu.button(BookMenu.UPGRADE));
        test.assertValueEqual(Grimoire.capacity(Grimoire.level(book)), 3277700, "max");
        test.assertValueEqual(menu.inventory.countItem(Items.LEATHER), 3, "max upgrade cost");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void levelAndGlint(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.CREATIVE);
        var menu = open(player, OFF_HAND);
        var book = menu.book();
        book.set(VALUE.get(), 9000);
        stock(menu.inventory);
        menu.clickMenuButton(player, menu.button(BookMenu.UPGRADE));
        test.assertValueEqual(book.getOrDefault(LEVEL.get(), 0), 1, "first upgrade");
        test.assertValueEqual(Grimoire.value(book), 1000, "do not restore excess");
        test.assertTrue(book.hasFoil() && !book.isEnchanted(), "level glint");
        book.enchant(player.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.MENDING), 1);
        book.remove(ENCHANTMENTS);
        var decoded = ItemStack.parse(player.registryAccess(), book.save(player.registryAccess())).orElseThrow();
        test.assertTrue(decoded.hasFoil() && Grimoire.level(decoded) == 1, "disenchanted book");
        decoded.remove(LEVEL.get());
        test.assertFalse(decoded.hasFoil(), "level zero");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void recoveryPriorityAndTiming(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var menu = open(player, OFF_HAND);
        var first = BOOK.toStack();
        menu.inventory.items.set(1, BOOK.toStack());
        menu.inventory.items.set(2, first);
        first.set(VALUE.get(), 3);
        menu.book().set(VALUE.get(), 50);
        var food = player.getFoodData();
        food.setFoodLevel(15);
        food.setSaturation(1.5F);
        player.tickCount = 199;
        Grimoire.tick(new PlayerTickEvent.Post(player));
        test.assertValueEqual(Grimoire.value(first), 3, "early recovery");
        player.tickCount++;
        Grimoire.tick(new PlayerTickEvent.Post(player));
        test.assertValueEqual(food.getFoodLevel(), 18, "priority");
        test.assertValueEqual(food.getSaturationLevel(), 1.5F, "saturation priority");
        test.assertValueEqual(Grimoire.value(menu.book()), 50, "second book");
        Grimoire.recover(player);
        test.assertValueEqual(food.getFoodLevel(), 20, "hunger");
        test.assertValueEqual(food.getSaturationLevel(), 20F, "saturation");
        test.assertValueEqual(Grimoire.value(menu.book()), 29, "rounding");
        food.setSaturation(19.9F);
        Grimoire.recover(player);
        Grimoire.recover(player);
        test.assertValueEqual(Grimoire.value(menu.book()), 28, "fraction");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void expandedFoodLimits(GameTestHelper test) {
        var food = test.makeMockPlayer(GameType.SURVIVAL).getFoodData();
        var limits = new FoodLimits(40, 40);
        food.setFoodLevel(12);
        food.setSaturation(8);
        test.assertValueEqual(limits.restore(food, 31), 31, "limited charge");
        test.assertValueEqual(food.getFoodLevel(), 40, "hunger first");
        test.assertValueEqual(food.getSaturationLevel(), 11F, "remaining charge");
        test.assertValueEqual(limits.restore(food, 100), 29, "expanded saturation");
        test.assertValueEqual(limits.restore(food, 100), 0, "full");
        test.assertValueEqual(new FoodLimits(20, 20).restore(food, 100), 0, "over cap");
        test.assertValueEqual(food.getFoodLevel(), 40, "preserve excess hunger");
        test.assertValueEqual(food.getSaturationLevel(), 40F, "preserve excess saturation");
        food.setSaturation(19.5F);
        test.assertValueEqual(new FoodLimits(40, 20).restore(food, 10), 1, "separate saturation limit");
        test.assertValueEqual(food.getSaturationLevel(), 20F, "saturation capped");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void staleAndInterrupted(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var menu = open(player, MAIN_HAND);
        menu.inventory.items.set(1, new ItemStack(Items.APPLE));
        var view = new BookMenu(1, test.makeMockPlayer(GameType.SURVIVAL).getInventory());
        syncTo(menu, view);
        test.assertValueEqual(view.maxHunger.get(), 20, "synced hunger cap");
        test.assertValueEqual(view.maxSaturation.get(), 20, "synced saturation cap");
        int stale = view.button(1);
        menu.inventory.items.set(1, new ItemStack(Items.BREAD));
        menu.clickMenuButton(player, stale);
        menu.broadcastChanges();
        test.assertTrue(view.inventory.items.get(1).is(Items.BREAD) && view.result.get() == BookMenu.CHANGED, "stale selection");
        menu.clickMenuButton(player, view.button(1));
        menu.broadcastChanges();
        test.assertValueEqual(Grimoire.value(view.book()), 11, "client sync");
        menu.inventory.selected = 2;
        test.assertFalse(menu.stillValid(player), "slot changed");
        menu.inventory.selected = 0;
        player.setItemInHand(MAIN_HAND, menu.book().copy());
        test.assertFalse(menu.stillValid(player), "replaced book");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void closeBeforeReply(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        // Initializing the inventory's crafting slots on a server level requires a ServerPlayer.
        var client = new FakePlayer(test.getLevel(), player.getGameProfile());
        var menu = open(player, OFF_HAND);
        menu.inventory.items.set(9, new ItemStack(Items.APPLE, 2));
        stock(menu.inventory);
        syncTo(player.inventoryMenu, client.inventoryMenu);
        // Deliver book packets to a discarded view, just as when the client has already closed it.
        syncTo(menu, new BookMenu(1, test.makeMockPlayer(GameType.SURVIVAL).getInventory()));
        menu.clickMenuButton(player, menu.button(9));
        menu.broadcastChanges();
        menu.clickMenuButton(player, menu.button(BookMenu.UPGRADE));
        menu.broadcastChanges();
        menu.removed(player);
        player.inventoryMenu.transferState(menu);
        player.inventoryMenu.broadcastChanges();
        test.assertValueEqual(client.getInventory().items.get(9).getCount(), 1, "stale food after closing");
        test.assertValueEqual(client.getInventory().countItem(Items.FEATHER), 4, "stale materials after closing");
        test.assertValueEqual(Grimoire.value(client.getOffhandItem()), 6, "stale value after closing");
        test.assertValueEqual(Grimoire.level(client.getOffhandItem()), 1, "stale level after closing");
        test.succeed();
    }

    private static void syncTo(AbstractContainerMenu menu, AbstractContainerMenu view) {
        menu.setSynchronizer(new ContainerSynchronizer() {
            public void sendInitialData(AbstractContainerMenu source, NonNullList<ItemStack> items, ItemStack cursor, int[] data) {
                view.initializeContents(source.incrementStateId(), items.stream().map(ItemStack::copy).toList(), cursor.copy());
                for (int i = 0; i < data.length; i++) view.setData(i, data[i]);
            }
            public void sendSlotChange(AbstractContainerMenu source, int slot, ItemStack stack) {
                view.setItem(slot, source.incrementStateId(), stack.copy());
            }
            public void sendCarriedChange(AbstractContainerMenu source, ItemStack stack) {
                view.setCarried(stack.copy());
            }
            public void sendDataChange(AbstractContainerMenu source, int id, int value) {
                view.setData(id, value);
            }
        });
    }
}
