package khangdz.iceclient.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.List;

public final class HudManager {
    private final List<HudWidget> widgets = List.of(
            new TextWidget("coordinates", "Coordinates", 1, 2, client -> client.player == null ? "XYZ: -" :
                    "XYZ: " + (int) Math.floor(client.player.getX()) + " / " + (int) Math.floor(client.player.getY())
                            + " / " + (int) Math.floor(client.player.getZ())),
            new TextWidget("fps", "FPS", 1, 9, client -> "FPS: " + client.getCurrentFps()),
            new KeystrokesWidget());

    public List<HudWidget> widgets() { return widgets; }

    public void render(MinecraftClient client, DrawContext context) {
        for (HudWidget widget : widgets) {
            if (widget.visible.get()) widget.render(client, context);
        }
    }
}
