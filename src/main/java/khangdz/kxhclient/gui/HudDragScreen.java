package khangdz.kxhclient.gui;

import khangdz.kxhclient.util.Lang;
import khangdz.kxhclient.gui.components.Theme;
import khangdz.kxhclient.hud.HudWidget;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Drags one HUD element; opened from that module's settings. */
public final class HudDragScreen extends Screen {
    private final Screen parent;
    private final HudWidget widget;
    private final Runnable onChange;
    private boolean dragging;
    private double grabX, grabY;

    public HudDragScreen(Screen parent, HudWidget widget, Runnable onChange) {
        super(Text.literal("Drag position"));
        this.parent = parent;
        this.widget = widget;
        this.onChange = onChange;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0x40000000);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        widget.render(client, context);
        context.fill(width / 2 - 30, height - 24, width / 2 + 30, height - 6, Theme.ACCENT);
        context.drawText(textRenderer, Lang.t("Done"), width / 2 - textRenderer.getWidth(Lang.t("Done")) / 2, height - 19,
                Theme.WHITE, false);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double x = click.x(), y = click.y();
        double left = widget.left(client, width), top = widget.top(client, height);
        if (x >= left && x <= left + widget.scaledWidth(client) && y >= top && y <= top + widget.scaledHeight(client)) {
            dragging = true;
            grabX = x - left;
            grabY = y - top;
        } else if (Math.abs(x - width / 2.0) <= 30 && y >= height - 24) {
            close();
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (dragging) {
            widget.moveTo(client, click.x() - grabX, click.y() - grabY, width, height);
            onChange.run();
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = false;
        return true;
    }

    @Override public void close() { client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}
