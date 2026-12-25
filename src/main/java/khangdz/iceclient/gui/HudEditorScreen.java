package khangdz.iceclient.gui;

import khangdz.iceclient.util.Lang;
import khangdz.iceclient.config.ConfigManager;
import khangdz.iceclient.gui.components.Theme;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Appearance editor for the ClickGUI: color theme and layout. */
public final class HudEditorScreen extends Screen {
    private static final int W = 210;
    private static final int CELL = 20;

    private final Screen parent;
    private final ConfigManager config;
    private int left, top, themeRows, height0;

    public HudEditorScreen(Screen parent, ConfigManager config) {
        super(Text.literal("HUD Editor"));
        this.parent = parent;
        this.config = config;
    }

    @Override
    protected void init() {
        themeRows = (Theme.count() + 1) / 2;
        height0 = 22 + themeRows * CELL + 14 + CELL * 2 + 4;
        left = (width - W) / 2;
        top = Math.max(0, (height - height0) / 2);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0x90000000);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(left, top, left + W, top + height0, Theme.BACKGROUND);
        context.fill(left, top, left + W, top + 18, Theme.PANEL);
        context.fill(left, top + 17, left + W, top + 18, Theme.ACCENT);
        context.drawText(textRenderer, Lang.t("Appearance"), left + 6, top + 5, Theme.WHITE, true);
        for (int i = 0; i < Theme.count(); i++) {
            int x = left + 4 + (i % 2) * (W / 2 - 3), y = top + 22 + (i / 2) * CELL;
            context.fill(x, y, x + W / 2 - 6, y + 18, i == Theme.index() ? Theme.ACCENT_DARK : Theme.ROW);
            context.fill(x + 4, y + 4, x + 14, y + 14, Theme.accent(i));
            context.drawText(textRenderer, Lang.t(Theme.name(i)), x + 20, y + 5, Theme.WHITE, false);
        }
        int y = layoutTop();
        context.drawText(textRenderer, Lang.t("Layout"), left + 6, y - 11, Theme.MUTED, false);
        button(context, left + 4, y, W / 2 - 6, "Horizontal", !Theme.vertical());
        button(context, left + W / 2 + 1, y, W / 2 - 6, "Vertical", Theme.vertical());
        button(context, left + 4, y + CELL, W - 8, "Done", false);
    }

    private int layoutTop() { return top + 22 + themeRows * CELL + 12; }

    private void button(DrawContext context, int x, int y, int w, String label, boolean active) {
        label = Lang.t(label);
        context.fill(x, y, x + w, y + 18, active ? Theme.ACCENT : Theme.ROW);
        context.drawText(textRenderer, label, x + (w - textRenderer.getWidth(label)) / 2, y + 5, Theme.WHITE, false);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double x = click.x() - left, y = click.y();
        if (x < 0 || x >= W) return true;
        boolean rightColumn = x >= W / 2.0;
        if (y >= top + 22 && y < top + 22 + themeRows * CELL) {
            int i = (int) ((y - top - 22) / CELL) * 2 + (rightColumn ? 1 : 0);
            if (i < Theme.count()) {
                Theme.select(i);
                config.markDirty();
            }
        } else if (y >= layoutTop() && y < layoutTop() + 18) {
            Theme.setVertical(rightColumn);
            config.markDirty();
        } else if (y >= layoutTop() + CELL && y < layoutTop() + CELL + 18) {
            close();
        }
        return true;
    }

    @Override public void close() { client.setScreen(parent); }
    @Override public void removed() { config.save(); }
    @Override public boolean shouldPause() { return false; }
}
