package khangdz.iceclient.hud;

import khangdz.iceclient.setting.BoolSetting;
import khangdz.iceclient.setting.ColorSetting;
import khangdz.iceclient.setting.NumberSetting;
import khangdz.iceclient.setting.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

import java.util.List;

/** Position is stored as a percentage of the free screen space, so it survives resolution changes. */
public abstract class HudWidget {
    public final String id;
    public final String name;
    public final BoolSetting visible = new BoolSetting("visible", "Enabled", true);
    public final NumberSetting x;
    public final NumberSetting y;
    public final NumberSetting size = new NumberSetting("size", "Size", 1.0, 0.5, 3.0, 0.1);
    public final ColorSetting color = new ColorSetting("color", "Color", 0xFFFFFF);
    public final NumberSetting opacity = new NumberSetting("opacity", "Opacity %", 100, 10, 100, 5);
    private final List<Setting> settings;

    protected HudWidget(String id, String name, double defaultX, double defaultY) {
        this.id = id;
        this.name = name;
        x = new NumberSetting("x", "X %", defaultX, 0, 100, 0.1);
        y = new NumberSetting("y", "Y %", defaultY, 0, 100, 0.1);
        settings = List.of(visible, x, y, size, color, opacity);
    }

    public List<Setting> settings() { return settings; }

    public abstract int width(MinecraftClient client);
    public abstract int height(MinecraftClient client);

    /** Draws at the origin; the caller applies position and scale. */
    protected abstract void draw(MinecraftClient client, DrawContext context, int textColor, int background);

    public float scaledWidth(MinecraftClient client) { return width(client) * (float) size.get(); }
    public float scaledHeight(MinecraftClient client) { return height(client) * (float) size.get(); }

    public float left(MinecraftClient client, int screenWidth) {
        return (float) (x.get() / 100.0) * Math.max(0, screenWidth - scaledWidth(client));
    }

    public float top(MinecraftClient client, int screenHeight) {
        return (float) (y.get() / 100.0) * Math.max(0, screenHeight - scaledHeight(client));
    }

    public void moveTo(MinecraftClient client, double left, double top, int screenWidth, int screenHeight) {
        double freeX = screenWidth - scaledWidth(client), freeY = screenHeight - scaledHeight(client);
        if (freeX > 0) x.set(MathHelper.clamp(left / freeX, 0, 1) * 100);
        if (freeY > 0) y.set(MathHelper.clamp(top / freeY, 0, 1) * 100);
    }

    public void render(MinecraftClient client, DrawContext context) {
        int alpha = (int) Math.round(opacity.get() * 2.55);
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(left(client, context.getScaledWindowWidth()), top(client, context.getScaledWindowHeight()));
        matrices.scale((float) size.get(), (float) size.get());
        draw(client, context, (alpha << 24) | color.get(), (alpha / 2) << 24);
        matrices.popMatrix();
    }
}
