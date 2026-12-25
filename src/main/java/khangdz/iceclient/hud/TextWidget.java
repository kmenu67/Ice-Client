package khangdz.iceclient.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.function.Function;

/** Single line of text, re-read a few times per second to limit allocations. */
public final class TextWidget extends HudWidget {
    private final Function<MinecraftClient, String> source;
    private String text = "";
    private long nextUpdate;

    public TextWidget(String id, String name, double x, double y, Function<MinecraftClient, String> source) {
        super(id, name, x, y);
        this.source = source;
    }

    private String text(MinecraftClient client) {
        long now = System.currentTimeMillis();
        if (now >= nextUpdate) {
            nextUpdate = now + 100;
            text = source.apply(client);
        }
        return text;
    }

    @Override public int width(MinecraftClient client) { return client.textRenderer.getWidth(text(client)) + 8; }
    @Override public int height(MinecraftClient client) { return 13; }

    @Override
    protected void draw(MinecraftClient client, DrawContext context, int textColor, int background) {
        context.fill(0, 0, width(client), 13, background);
        context.drawText(client.textRenderer, text(client), 4, 3, textColor, true);
    }
}
