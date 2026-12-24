package khangdz.iceclient.gui;

import khangdz.iceclient.config.ConfigManager;
import khangdz.iceclient.gui.components.SettingsPanel;
import khangdz.iceclient.gui.components.Theme;
import khangdz.iceclient.hud.HudManager;
import khangdz.iceclient.hud.HudWidget;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

/** Live preview: widgets are drawn by the same code used during gameplay. */
public final class HudEditorScreen extends Screen {
    private static final int TAB = 72;

    private final Screen parent;
    private final HudManager hud;
    private final ConfigManager config;
    private HudWidget selected;
    private SettingsPanel panel;
    private HudWidget dragged;
    private double grabX, grabY;
    private boolean panelOnRight = true;

    public HudEditorScreen(Screen parent, HudManager hud, ConfigManager config) {
        super(Text.literal("HUD Editor"));
        this.parent = parent;
        this.hud = hud;
        this.config = config;
    }

    private void select(HudWidget widget) {
        if (panel != null) panel.commit();
        selected = widget;
        panel = new SettingsPanel(textRenderer, widget.settings(), config::markDirty);
        panelOnRight = widget.x.get() < 50;
    }

    @Override
    protected void init() {
        if (selected == null) select(hud.widgets().getFirst());
    }

    private int panelWidth() { return Math.min(150, width / 2); }
    private int panelLeft() { return panelOnRight ? width - panelWidth() : 0; }
    private int tabsLeft() { return (width - TAB * (hud.widgets().size() + 1)) / 2; }
    private int tabsTop() { return height - 22; }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0x40000000);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        for (HudWidget widget : hud.widgets()) {
            if (widget.visible.get()) widget.render(client, context);
            int x = (int) widget.left(client, width), y = (int) widget.top(client, height);
            int w = (int) widget.scaledWidth(client), h = (int) widget.scaledHeight(client);
            int color = widget == selected ? Theme.RED : 0x80FFFFFF;
            context.fill(x - 1, y - 1, x + w + 1, y, color);
            context.fill(x - 1, y + h, x + w + 1, y + h + 1, color);
            context.fill(x - 1, y, x, y + h, color);
            context.fill(x + w, y, x + w + 1, y + h, color);
        }
        // The panel is hidden while dragging so it never blocks the target position.
        if (dragged == null) {
            int x = panelLeft(), w = panelWidth();
            context.fill(x, 0, x + w, tabsTop() - 2, Theme.BACKGROUND);
            context.drawText(textRenderer, selected.name, x + 6, 6, Theme.WHITE, true);
            panel.setBounds(x + 2, 20, w - 4, tabsTop() - 24);
            panel.render(context);
        }
        int x = tabsLeft();
        for (HudWidget widget : hud.widgets()) {
            tab(context, x, widget.name, widget == selected ? Theme.RED : Theme.ROW);
            x += TAB;
        }
        tab(context, x, "Done", Theme.DARK_RED);
    }

    private void tab(DrawContext context, int x, String label, int color) {
        context.fill(x + 1, tabsTop(), x + TAB - 1, tabsTop() + 18, color);
        context.drawText(textRenderer, label, x + (TAB - textRenderer.getWidth(label)) / 2, tabsTop() + 5,
                Theme.WHITE, false);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        panel.commit();
        if (my >= tabsTop()) {
            int index = (int) Math.floor((mx - tabsLeft()) / TAB);
            if (index == hud.widgets().size()) close();
            else if (index >= 0 && index < hud.widgets().size()) select(hud.widgets().get(index));
            return true;
        }
        if (mx >= panelLeft() && mx < panelLeft() + panelWidth()) {
            panel.press(mx, my);
            return true;
        }
        for (HudWidget widget : hud.widgets().reversed()) {
            float x = widget.left(client, width), y = widget.top(client, height);
            if (mx >= x && mx <= x + widget.scaledWidth(client) && my >= y && my <= y + widget.scaledHeight(client)) {
                if (widget != selected) select(widget);
                dragged = widget;
                grabX = mx - x;
                grabY = my - y;
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (dragged != null) {
            dragged.moveTo(client, click.x() - grabX, click.y() - grabY, width, height);
            config.markDirty();
        } else {
            panel.drag(click.x(), click.y(), deltaY);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragged != null) {
            panelOnRight = dragged.x.get() < 50;
            dragged = null;
            config.save();
        } else {
            panel.release(click.x(), click.y());
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        panel.scroll(vertical);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (panel.isEditing()) {
            panel.editKey(input.key());
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        panel.type(input.asString());
        return true;
    }

    @Override
    public void close() { client.setScreen(parent); }

    @Override
    public void removed() {
        panel.commit();
        config.save();
    }

    @Override
    public boolean shouldPause() { return false; }
}
