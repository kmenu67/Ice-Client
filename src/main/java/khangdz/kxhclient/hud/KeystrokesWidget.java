package khangdz.kxhclient.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.GameOptions;

public final class KeystrokesWidget extends HudWidget {
    public KeystrokesWidget() {
        super("keystrokes", "Keystrokes", 1, 60);
    }

    @Override public int width(MinecraftClient client) { return 58; }
    @Override public int height(MinecraftClient client) { return 68; }

    @Override
    protected void draw(MinecraftClient client, DrawContext context, int textColor, int background) {
        GameOptions o = client.options;
        key(client, context, "W", 20, 0, 18, o.forwardKey.isPressed(), textColor, background);
        key(client, context, "A", 0, 20, 18, o.leftKey.isPressed(), textColor, background);
        key(client, context, "S", 20, 20, 18, o.backKey.isPressed(), textColor, background);
        key(client, context, "D", 40, 20, 18, o.rightKey.isPressed(), textColor, background);
        key(client, context, "LMB", 0, 40, 28, o.attackKey.isPressed(), textColor, background);
        key(client, context, "RMB", 30, 40, 28, o.useKey.isPressed(), textColor, background);
        key(client, context, "SPACE", 0, 60, 58, o.jumpKey.isPressed(), textColor, background);
    }

    private void key(MinecraftClient client, DrawContext context, String label, int x, int y, int width,
                     boolean pressed, int textColor, int background) {
        int height = y == 60 ? 8 : 18;
        context.fill(x, y, x + width, y + height, pressed ? (textColor & 0xFF000000) | 0x8B0000 : background);
        if (height == 8) {
            context.fill(x + 17, y + 3, x + width - 17, y + 5, textColor);
            return;
        }
        int textX = x + (width - client.textRenderer.getWidth(label)) / 2;
        context.drawText(client.textRenderer, label, textX, y + 5, textColor, false);
    }
}
