package com.catseed.gluttonygrimoire;

import static com.catseed.gluttonygrimoire.GluttonyGrimoire.*;

import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.LanguageProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

@EventBusSubscriber(modid = ID)
public final class BookData {
    @SubscribeEvent
    public static void gather(GatherDataEvent event) {
        var generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        generator.addProvider(event.includeServer(), new RecipeProvider(output, event.getLookupProvider()) {
            @Override
            protected void buildRecipes(RecipeOutput recipes) {
                ShapelessRecipeBuilder.shapeless(RecipeCategory.FOOD, BOOK)
                        .requires(Items.COD).requires(Items.CHICKEN).requires(Items.BEEF)
                        .requires(Items.MUTTON).requires(Items.BOOK)
                        .unlockedBy("has_book", has(Items.BOOK)).save(recipes);
            }
        });
        generator.addProvider(event.includeClient(), new ItemModelProvider(output, ID, event.getExistingFileHelper()) {
            @Override protected void registerModels() {
                basicItem(BOOK.getId());
            }
        });
        generator.addProvider(event.includeClient(), language(output, true));
        generator.addProvider(event.includeClient(), language(output, false));
    }

    private static LanguageProvider language(PackOutput output, boolean zh) {
        return new LanguageProvider(output, ID, zh ? "zh_cn" : "en_us") {
            private void line(String key, String chinese, String english) {
                add(ID + "." + key, zh ? chinese : english);
            }

            @Override protected void addTranslations() {
                String name = zh ? "饕餮魔法书" : "Gluttony Grimoire";
                add("itemGroup." + ID, name);
                add(BOOK.get(), name);
                line("stored", "饕餮值 %s / %s", "Gluttony %s / %s");
                line("use", "右键打开，吞食背包中的食物或升级", "Use to feed or upgrade the grimoire");
                line("interval", "每 %s 秒先补饥饿值，再补饱和度", "Restores hunger, then saturation, every %s s");
                line("level", "等级", "Level");
                line("value", "饕餮值", "Gluttony");
                line("hunger", "饥饿值", "Hunger");
                line("saturation", "饱和度", "Saturation");
                line("inventory", "背包", "Inventory");
                line("select", "点选背包中的食物", "Select food from your inventory");
                line("one", "吞食 1 个", "Feed one");
                line("all", "全部吞食", "Feed stack");
                line("full", "饕餮值已满", "The grimoire is full");
                line("fed", "吞食 %s 个，饕餮值 +%s", "Consumed %s, +%s Gluttony");
                line("cookie_hint", "两个按钮都只喂一次，不消耗曲奇", "Both buttons feed once and keep the cookie");
                line("cookie_fed", "饕餮值 +%s，曲奇已保留", "+%s Gluttony, cookie kept");
                line("upgrade", "升级魔法书", "Upgrade");
                line("capacity", "饕餮值上限", "Capacity");
                line("materials", "升级材料", "Materials");
                line("owned", "持有 / 需要", "Owned / Required");
                line("confirm", "确认升级", "Upgrade now");
                line("max", "已达到最高等级", "Maximum level reached");
                line("missing", "升级材料不足", "Missing materials");
                line("success", "升级成功！当前等级 %s", "Upgraded to level %s");
                line("wait", "等待服务器确认…", "Waiting for server…");
                line("timeout", "未收到结果，请关闭后重新打开", "No response. Close and reopen the book.");
                line("changed", "背包已变化，请重新选择", "Inventory changed. Select again.");
            }
        };
    }
}
