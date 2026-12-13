package com.catseed.gluttonygrimoire;

import static com.catseed.gluttonygrimoire.GluttonyGrimoire.*;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = ID, value = Dist.CLIENT)
final class BookScreen extends AbstractContainerScreen<BookMenu> {
    private static final ResourceLocation PANEL = ResourceLocation.withDefaultNamespace("popup/background");
    private static final int GOLD = 0xFFDA82, WHITE = 0xFFFFFF, MUTED = 0xCECAC1, GREEN = 0xAAEE91, RED = 0xFF9999;
    private static final int GRID_X = 130, GRID_Y = 44;
    private enum Motion { OPEN, TURN, CLOSE, STILL }
    private static final int OPEN_MS = 260, TURN_MS = 210, CLOSE_MS = 180;
    private static BookScreen closing;
    private Motion motion = Motion.OPEN;
    private long started = Util.getMillis();
    private float closeFrom = 1F;
    private List<Button> mainButtons, upgradeButtons;
    private boolean upgrading;
    private int selected = -1;
    private ItemStack selection = ItemStack.EMPTY;
    private int pending, waited, feedback;
    private Button one, all, confirm;

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(MENU.get(), BookScreen::new);
    }

    BookScreen(BookMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 306;
        imageHeight = 190;
    }

    @Override
    protected void init() {
        super.init();
        Button close = button(Component.literal("×"), 274, 7, 20, this::closeBook);
        one = button(text("one"), GRID_X, 143, 79, () -> feed(false));
        all = button(text("all"), GRID_X + 83, 143, 79, () -> feed(true));
        confirm = button(text("confirm"), 156, 143, 116, () -> send(BookMenu.UPGRADE));
        mainButtons = List.of(close, button(text("upgrade"), 13, 143, 104, () -> page(true)), one, all);
        upgradeButtons = List.of(close, button(CommonComponents.GUI_BACK, 34, 143, 116, () -> page(false)), confirm);
        // Both pages can be visible, but only the destination belongs to the input tree.
        for (Button widget : upgrading ? upgradeButtons : mainButtons) addRenderableWidget(widget);
        updateButtons();
    }

    private Button button(Component label, int x, int y, int width, Runnable action) {
        return Button.builder(label, b -> action.run()).bounds(leftPos + x, topPos + y, width, 20).build();
    }

    private void page(boolean upgrade) {
        if (motion == Motion.CLOSE || upgrading == upgrade || minecraft.screen != this) return;
        // Back during a page turn reverses the same curve from the current position.
        long elapsed = motion == Motion.TURN ? Math.round((1F - progress()) * TURN_MS) : 0;
        motion = Motion.TURN;
        started = Util.getMillis() - elapsed;
        upgrading = upgrade;
        feedback = 0;
        rebuildWidgets();
    }

    @Override public void onClose() {
        if (upgrading) page(false);
        else closeBook();
    }

    private void closeBook() {
        if (minecraft.screen != this || minecraft.player == null || minecraft.player.containerMenu != menu) return;
        // Release the container and restore normal input immediately. Only the visual tail survives.
        closeFrom = motion == Motion.OPEN ? progress() : 1F;
        closing = motion == Motion.TURN ? null : this;
        motion = Motion.CLOSE;
        started = Util.getMillis();
        super.onClose();
    }

    private boolean canDrawExit() {
        return minecraft.screen == null && minecraft.getOverlay() == null && minecraft.level != null
                && minecraft.player == menu.inventory.player && minecraft.player.containerMenu == minecraft.player.inventoryMenu
                && width == minecraft.getWindow().getGuiScaledWidth() && height == minecraft.getWindow().getGuiScaledHeight()
                && progress() < 1F;
    }

    @SubscribeEvent
    public static void renderExit(RenderGuiEvent.Pre event) {
        if (closing == null) return;
        if (!closing.canDrawExit()) {
            closing = null;
            return;
        }
        closing.animate(event.getGuiGraphics(), closing.progress(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }

    @SubscribeEvent
    public static void clearExit(ClientTickEvent.Post event) {
        // The HUD may not render while hidden, minimized or leaving the world.
        if (closing != null && !closing.canDrawExit()) closing = null;
    }

    private float progress() {
        int duration = switch (motion) {
            case TURN -> TURN_MS;
            case CLOSE -> CLOSE_MS;
            default -> OPEN_MS;
        };
        return Math.min(1F, (Util.getMillis() - started) / (float) duration);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (motion == Motion.STILL) return super.keyPressed(key, scan, modifiers);
        if (key == InputConstants.KEY_ESCAPE || minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(key, scan))) {
            onClose();
        }
        return true;
    }

    private void feed(boolean stack) {
        if (selected >= 0 && ItemStack.matches(selection, menu.inventory.items.get(selected))) {
            send(selected + (stack ? Inventory.INVENTORY_SIZE : 0));
        }
    }

    private void send(int action) {
        if (motion != Motion.STILL || pending != 0 || menu.ticket.get() == 0) return;
        pending = menu.ticket.get();
        waited = feedback = 0;
        updateButtons();
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.button(action));
    }

    private void updateButtons() {
        boolean ready = pending == 0 && menu.ticket.get() != 0;
        int level = Grimoire.level(menu.book());
        confirm.active = ready && (upgrading || motion == Motion.TURN) && level < Grimoire.MAX_LEVEL && Grimoire.canUpgrade(menu.inventory);
        one.active = all.active = ready && selected >= 0 && Grimoire.value(menu.book()) < Grimoire.capacity(level);
    }

    @Override
    protected void containerTick() {
        if (pending != 0 && pending == menu.ticket.get()) {
            waited++;
        } else {
            if (pending != 0) {
                pending = 0;
                feedback = 45;
            } else if (feedback > 0) feedback--;
            if (selected >= 0) {
                ItemStack current = menu.inventory.items.get(selected);
                if (ItemStack.isSameItemSameComponents(selection, current) && points(current) > 0) {
                    selection.setCount(current.getCount());
                } else {
                    selected = -1;
                    selection = ItemStack.EMPTY;
                }
            }
        }
        updateButtons();
    }

    private int points(ItemStack stack) {
        return Grimoire.serving(stack, menu.inventory.player).points();
    }

    private int at(double x, double y) {
        if (upgrading || x < GRID_X || x >= GRID_X + 162 || y < GRID_Y) return -1;
        int col = (int) (x - GRID_X) / 18;
        int dy = (int) (y - GRID_Y);
        if (dy < 54) return 9 + dy / 18 * 9 + col;
        return dy >= 59 && dy < 77 ? col : -1;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (motion != Motion.STILL) return true;
        int index = at(x - leftPos, y - topPos);
        if (index < 0) return super.mouseClicked(x, y, button);
        if (button == 0 && pending == 0) selectFood(index);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return motion != Motion.STILL || super.mouseReleased(x, y, button);
    }

    private void selectFood(int index) {
        ItemStack stack = menu.inventory.items.get(index);
        if (points(stack) <= 0) return;
        selected = index;
        selection = stack.copy();
        feedback = 0;
        updateButtons();
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blitSprite(PANEL, leftPos, topPos, imageWidth, imageHeight);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        drawContents(g, upgrading, at(mouseX - leftPos, mouseY - topPos));
    }

    private void drawContents(GuiGraphics g, boolean upgrade, int hover) {
        g.renderItem(menu.book(), 13, 9);
        g.drawCenteredString(font, upgrade ? text("upgrade") : title, 153, 13, GOLD);
        g.fill(13, 29, 293, 30, 0xFF806640);
        if (menu.ticket.get() == 0) return;
        int level = Grimoire.level(menu.book());
        if (upgrade) drawUpgrade(g, level);
        else drawInventory(g, level, hover);
        drawStatus(g, level, upgrade);
    }

    private void drawInventory(GuiGraphics g, int level, int hover) {
        int stored = Grimoire.value(menu.book()), max = Grimoire.capacity(level);
        g.drawString(font, text("level"), 14, 37, MUTED);
        right(g, level + " / " + Grimoire.MAX_LEVEL, 117, 37, WHITE);
        g.drawString(font, text("value"), 14, 55, MUTED);
        g.drawString(font, stored + " / " + max, 14, 67, GOLD);
        g.fill(13, 80, 117, 88, 0xFF121212);
        int end = 14 + (int) (102L * Math.min(stored, max) / max);
        if (end > 14) {
            g.fill(14, 81, end, 87, 0xFFCC731E);
            g.fill(14, 81, end, 83, 0xFFFFD668);
        }
        g.drawString(font, text("hunger"), 14, 101, MUTED);
        right(g, menu.hunger.get() + " / " + FoodConstants.MAX_FOOD, 117, 101, WHITE);
        g.drawString(font, text("saturation"), 14, 119, MUTED);
        right(g, menu.saturation.get() / 10F + " / " + FoodConstants.MAX_FOOD, 117, 119, WHITE);
        g.drawString(font, text("inventory"), GRID_X, 33, MUTED);
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            int x = GRID_X + i % 9 * 18;
            int y = GRID_Y + (i < 9 ? 59 : (i / 9 - 1) * 18);
            ItemStack stack = menu.inventory.items.get(i);
            boolean edible = points(stack) > 0;
            int border = i == selected ? 0xFFFFCB56 : i == hover ? 0xFFFBF5DF : 0xFF242424;
            g.fill(x, y, x + 18, y + 18, border);
            g.fill(x + 1, y + 1, x + 17, y + 17, i == selected ? 0xFF92703A : 0xFF706F6D);
            if (stack.isEmpty()) continue;
            g.renderItem(stack, x + 1, y + 1);
            g.renderItemDecorations(font, stack, x + 1, y + 1);
            if (!edible) g.fill(x + 1, y + 1, x + 17, y + 17, 250, 0xA0101010);
        }
        if (selected < 0) {
            g.drawCenteredString(font, text("select"), 211, 128, MUTED);
        } else {
            String amount = "×" + selection.getCount() + "  +" + points(selection);
            g.drawString(font, font.plainSubstrByWidth(selection.getHoverName().getString(), Math.max(0, 157 - font.width(amount))), GRID_X, 128, WHITE);
            right(g, amount, 292, 128, GREEN);
        }
    }

    private void drawUpgrade(GuiGraphics g, int level) {
        boolean max = level >= Grimoire.MAX_LEVEL;
        g.drawString(font, text("level"), 35, 37, MUTED);
        right(g, max ? "" + level : level + " → " + (level + 1), 271, 37, GOLD);
        g.drawString(font, text("capacity"), 35, 52, MUTED);
        right(g, Grimoire.capacity(level) + (max ? "" : " → " + Grimoire.capacity(level + 1)), 271, 52, GOLD);
        g.drawString(font, text("materials"), 35, 70, MUTED);
        right(g, text("owned").getString(), 271, 70, MUTED);
        int y = 82;
        for (var cost : Grimoire.COSTS) {
            int have = cost.owned(menu.inventory);
            g.renderItem(cost.item().getDefaultInstance(), 34, y);
            g.drawString(font, cost.item().getDescription(), 56, y + 4, WHITE);
            right(g, have + " / " + cost.count(), 271, y + 4, have >= cost.count() ? GREEN : RED);
            y += 19;
        }
    }

    private void right(GuiGraphics g, String label, int x, int y, int color) {
        g.drawString(font, label, x - font.width(label), y, color);
    }

    private void drawStatus(GuiGraphics g, int level, boolean upgrade) {
        Component status = text("interval", Grimoire.SECONDS);
        int color = MUTED;
        if (pending != 0) {
            status = text(waited >= 160 ? "timeout" : "wait");
        } else if (feedback > 0) {
            int result = menu.result.get();
            color = result == BookMenu.CHANGED ? RED : GREEN;
            status = switch (result) {
                case BookMenu.CHANGED -> text("changed");
                case BookMenu.UPGRADED -> text("success", level);
                case BookMenu.REUSED -> text("cookie_fed", menu.gain.get());
                default -> text("fed", result, menu.gain.get());
            };
        } else if (upgrade && level >= Grimoire.MAX_LEVEL) {
            status = text("max");
        } else if (upgrade && !Grimoire.canUpgrade(menu.inventory)) {
            status = text("missing");
            color = RED;
        } else if (!upgrade && Grimoire.value(menu.book()) >= Grimoire.capacity(level)) {
            status = text("full");
            color = GOLD;
        } else if (!upgrade && selected >= 0 && Grimoire.serving(selection, menu.inventory.player).reusable()) {
            status = text("cookie_hint");
        }
        g.drawCenteredString(font, status, 153, 170, color);
    }

    @Override
    public void render(GuiGraphics g, int x, int y, float partialTick) {
        if (motion != Motion.STILL) {
            float t = progress();
            if (t < 1F) {
                animate(g, t, partialTick);
                return;
            }
            clearFocus();
            setDragging(false);
            motion = Motion.STILL;
        }
        super.render(g, x, y, partialTick);
        int index = at(x - leftPos, y - topPos);
        if (index >= 0) {
            ItemStack stack = menu.inventory.items.get(index);
            if (!stack.isEmpty()) g.renderTooltip(font, stack, x, y);
        }
    }

    private void animate(GuiGraphics g, float t, float partialTick) {
        if (motion == Motion.TURN) {
            renderTransparentBackground(g);
            // Both pages follow the same cubic curve. Never move the full-screen shade.
            float u = Math.min(t, 1F - t);
            float travel = 4F * u * u * u;
            if (t > 0.5F) travel = 1F - travel;
            // Limit the gap on ultra-wide displays so both pages never disappear at once.
            int viewport = Math.min(width, imageWidth + 120);
            int edge = (width - viewport) / 2;
            g.enableScissor(edge, 0, edge + viewport, height);
            int span = upgrading ? viewport : -viewport;
            int outgoing = -Math.round(span * travel);
            drawSlidingPage(g, !upgrading, outgoing, 1F, partialTick);
            drawSlidingPage(g, upgrading, outgoing + span, 1F, partialTick);
            g.disableScissor();
            return;
        }

        float alpha = motion == Motion.OPEN ? fadeIn(t) : fadeIn(closeFrom) * (1F - fadeIn(t));
        float offset = motion == Motion.OPEN ? 1F - slideIn(t) : 1F - slideIn(closeFrom) * (1F - fadeIn(t));
        g.fillGradient(0, 0, width, height, Math.round(192 * alpha) << 24 | 0x101010,
                Math.round(208 * alpha) << 24 | 0x101010);
        drawSlidingPage(g, upgrading, -Math.round(Math.max(width * 0.75F, leftPos + imageWidth) * offset), alpha, partialTick);
    }

    private static float fadeIn(float t) {
        float left = 1F - t;
        return 1F - left * left * left;
    }

    private static float slideIn(float t) {
        return t >= 1F ? 1F : 1F - (float) Math.pow(2, -10F * t);
    }

    private void drawSlidingPage(GuiGraphics g, boolean upgrade, int dx, float alpha, float partialTick) {
        if (alpha <= 0F || leftPos + dx >= width || leftPos + dx + imageWidth <= 0) return;
        g.pose().pushPose();
        g.pose().translate(dx, 0, 0);
        RenderSystem.enableBlend();
        g.setColor(1F, 1F, 1F, alpha);
        renderBg(g, partialTick, -1, -1);
        g.pose().translate(leftPos, topPos, 0);
        drawContents(g, upgrade, -1);
        g.setColor(1F, 1F, 1F, 1F);
        g.pose().translate(-leftPos, -topPos, 0);
        for (Button widget : upgrade ? upgradeButtons : mainButtons) {
            widget.setAlpha(alpha);
            widget.render(g, -1, -1, partialTick);
            widget.setAlpha(1F);
        }
        g.pose().popPose();
    }
}
