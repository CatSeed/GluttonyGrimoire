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
import net.minecraft.world.level.Level;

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
        lines.add(text("level").append(" " + Grimoire.level(stack)).withStyle(ChatFormatting.GRAY));
        lines.add(text("stored", Grimoire.value(stack), Grimoire.capacity(Grimoire.level(stack))).withStyle(ChatFormatting.GOLD));
        lines.add(text("use").withStyle(ChatFormatting.GRAY));
        lines.add(text("interval", Grimoire.SECONDS).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return Grimoire.level(stack) > 0 || super.isFoil(stack);
    }
}
