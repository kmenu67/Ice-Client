package khangdz.iceclient.module.misc;

import khangdz.iceclient.IceClient;
import khangdz.iceclient.gui.HudDragScreen;
import khangdz.iceclient.hud.HudWidget;
import khangdz.iceclient.module.Category;
import khangdz.iceclient.module.Module;
import khangdz.iceclient.setting.ActionSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** A HUD element that is switched on and off like any other module. */
public final class HudModule extends Module {
    private final HudWidget widget;

    public HudModule(HudWidget widget, String description) {
        super(widget.id, widget.name, description, Category.MISC);
        this.widget = widget;
        add(new ActionSetting("Drag position", () -> {
            MinecraftClient client = MinecraftClient.getInstance();
            client.setScreen(new HudDragScreen(client.currentScreen, widget, IceClient::markConfigDirty));
        }));
        add(widget.x);
        add(widget.y);
        add(widget.size);
        add(widget.color);
        add(widget.opacity);
        setEnabled(true);
    }

    @Override
    public void render(MinecraftClient client, DrawContext context, float tickDelta) {
        if (!(client.currentScreen instanceof HudDragScreen)) widget.render(client, context);
    }
}
