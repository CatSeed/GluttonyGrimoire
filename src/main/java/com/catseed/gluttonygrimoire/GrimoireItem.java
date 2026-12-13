package com.catseed.gluttonygrimoire;

import static com.catseed.gluttonygrimoire.GluttonyGrimoire.*;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

final class GrimoireItem extends Item {
    GrimoireItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide && !player.isSpectator()) {
            player.openMenu(new SimpleMenuProvider((id, inventory, owner) ->
                    new BookMenu(id, inventory, hand), getDescription()));
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(text("stored", Grimoire.value(stack), Grimoire.capacity(Grimoire.level(stack))).withStyle(ChatFormatting.GOLD));
        lines.add(text("use").withStyle(ChatFormatting.GRAY));
        lines.add(text("interval", Grimoire.SECONDS).withStyle(ChatFormatting.GRAY));
    }

    // Vanilla only translates a few Roman numerals. Replace just our own visible enchantment line.
    static void formatLevel(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(BOOK.get())) return;
        for (var entry : stack.getTagEnchantments().entrySet()) {
            if (!entry.getKey().is(GLUTTONY)) continue;
            var lines = event.getToolTip();
            int index = lines.indexOf(Enchantment.getFullname(entry.getKey(), entry.getIntValue()));
            if (index > 0) {
                lines.set(index, entry.getKey().value().description().copy()
                        .append(" " + Grimoire.level(stack)).withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
