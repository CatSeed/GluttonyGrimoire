package com.catseed.gluttonygrimoire;

import com.mojang.serialization.Codec;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(GluttonyGrimoire.ID)
public final class GluttonyGrimoire {
    public static final String ID = "gluttonygrimoire";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    static final ResourceKey<Enchantment> GLUTTONY = ResourceKey.create(Registries.ENCHANTMENT,
            ResourceLocation.fromNamespaceAndPath(ID, "gluttony"));
    static final Supplier<DataComponentType<Integer>> VALUE = number("gluttony_value", Grimoire.capacity(Grimoire.MAX_LEVEL));
    static final Supplier<DataComponentType<Integer>> OVERFLOW = number("extra_levels", Grimoire.MAX_LEVEL - Grimoire.NATIVE_MAX);
    static final DeferredItem<GrimoireItem> BOOK = ITEMS.register("book", GrimoireItem::new);
    static final Supplier<MenuType<BookMenu>> MENU = MENUS.register("book",
            () -> new MenuType<>(BookMenu::new, FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<CreativeModeTab> TAB = TABS.register("books", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + ID)).icon(BOOK::toStack)
            .displayItems(List.of(BOOK)).build());

    public GluttonyGrimoire(IEventBus bus) {
        COMPONENTS.register(bus);
        ITEMS.register(bus);
        MENUS.register(bus);
        TABS.register(bus);
        NeoForge.EVENT_BUS.addListener(Grimoire::tick);
        NeoForge.EVENT_BUS.addListener(GrimoireItem::formatLevel);
    }

    private static Supplier<DataComponentType<Integer>> number(String name, int max) {
        return COMPONENTS.registerComponentType(name, builder ->
                builder.persistent(Codec.intRange(0, max)).networkSynchronized(ByteBufCodecs.VAR_INT));
    }

    static MutableComponent text(String key, Object... args) {
        return Component.translatable(ID + "." + key, args);
    }
}
