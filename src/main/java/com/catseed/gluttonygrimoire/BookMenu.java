package com.catseed.gluttonygrimoire;

import static com.catseed.gluttonygrimoire.GluttonyGrimoire.*;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

final class BookMenu extends AbstractContainerMenu {
    static final int UPGRADE = 2 * Inventory.INVENTORY_SIZE;
    static final int REUSED = 0;
    static final int CHANGED = -1;
    static final int UPGRADED = -2;
    final Inventory inventory;
    private final Level world;
    private final ItemStack original;
    private final DataSlot bookIndex = addDataSlot(DataSlot.standalone());
    final DataSlot hunger = addDataSlot(DataSlot.standalone());
    final DataSlot saturation = addDataSlot(DataSlot.standalone());
    final DataSlot maxHunger = addDataSlot(DataSlot.standalone());
    final DataSlot maxSaturation = addDataSlot(DataSlot.standalone());
    final DataSlot result = addDataSlot(DataSlot.standalone());
    final DataSlot gain = addDataSlot(DataSlot.standalone());
    // Sent after inventory and result updates, so the screen can acknowledge exactly one request.
    final DataSlot ticket = addDataSlot(DataSlot.standalone());

    BookMenu(int id, Inventory inventory) {
        this(id, inventory, null);
    }

    BookMenu(int id, Inventory inventory, InteractionHand hand) {
        super(MENU.get(), id);
        this.inventory = inventory;
        world = inventory.player.level();
        original = hand == null ? ItemStack.EMPTY : inventory.player.getItemInHand(hand);
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) addMirror(i);
        addMirror(Inventory.SLOT_OFFHAND);
        if (hand != null) {
            bookIndex.set(hand == InteractionHand.MAIN_HAND ? inventory.selected : Inventory.SLOT_OFFHAND);
            ticket.set(1 + inventory.player.getRandom().nextInt(511));
            updateFood();
        }
    }

    private void addMirror(int index) {
        addSlot(new Slot(inventory, index, 0, 0) {
            @Override public boolean isActive() { return false; }
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return false; }
        });
    }

    ItemStack book() {
        return inventory.getItem(bookIndex.get());
    }

    @Override
    public boolean stillValid(Player player) {
        return player == inventory.player && player.level() == world && player.isAlive() && !player.isSpectator()
                && (bookIndex.get() == Inventory.SLOT_OFFHAND || bookIndex.get() == inventory.selected)
                && original == book() && original.is(BOOK.get()) && original.getCount() == 1;
    }

    private void updateFood() {
        var food = inventory.player.getFoodData();
        if (maxHunger.get() == 0 || inventory.player.tickCount % 20 == 0) {
            var limits = FoodLimits.detect();
            maxHunger.set(limits.hunger());
            maxSaturation.set(limits.saturation());
        }
        hunger.set(food.getFoodLevel());
        saturation.set(Math.round(10 * food.getSaturationLevel()));
    }

    @Override
    public void broadcastChanges() {
        if (!world.isClientSide) updateFood();
        super.broadcastChanges();
    }

    // A native button ID carries a 9-bit ticket, the vanilla 15-bit inventory revision and a 7-bit action.
    int button(int action) {
        return ticket.get() << 22 | getStateId() << 7 | action;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        int action = id & 127;
        if (player.containerMenu != this || !stillValid(player) || id >>> 22 != ticket.get() || action > UPGRADE) {
            return false;
        }
        // Flush changes made between the last server tick and this packet before checking the revision.
        broadcastChanges();
        boolean current = id == button(action);
        ticket.set(ticket.get() % 511 + 1);
        result.set(CHANGED);
        gain.set(0);
        if (!current) return true;
        if (action == UPGRADE) {
            if (Grimoire.upgrade(inventory, original)) {
                result.set(UPGRADED);
                player.playNotifySound(SoundEvents.PLAYER_LEVELUP, player.getSoundSource(), 0.7F, 1F);
            }
        } else {
            var meal = Grimoire.feed(inventory, original, action % Inventory.INVENTORY_SIZE,
                    action >= Inventory.INVENTORY_SIZE);
            if (meal.gain() > 0) {
                result.set(meal.consumed());
                gain.set(meal.gain());
                player.playNotifySound(SoundEvents.GENERIC_EAT, player.getSoundSource(), 0.8F, 0.9F);
            }
        }
        return true;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        // The client ignores packets for an already closed book. Sync changed slots via the
        // player inventory before vanilla transfers this menu's last sent state into it.
        if (!world.isClientSide && player == inventory.player) player.inventoryMenu.broadcastChanges();
    }

    @Override public void clicked(int slot, int button, ClickType type, Player player) {}
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
