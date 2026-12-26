package khangdz.kxhclient.module.misc;

import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.setting.NumberSetting;
import khangdz.kxhclient.util.Lang;
import khangdz.kxhclient.util.Notify;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Items;

/** Shows module changes and a few combat events in the top right corner. */
public final class Notifications extends Module {
    private final BoolSetting modules = add(new BoolSetting("modules", "Module changes", true));
    private final BoolSetting totem = add(new BoolSetting("totem", "Totem used", true));
    private final BoolSetting kills = add(new BoolSetting("kills", "Target killed", true));
    private final BoolSetting lowHealth = add(new BoolSetting("low_health", "Low health", true));
    private final NumberSetting threshold = add(new NumberSetting("threshold", "Low health at", 8, 1, 19, 1));
    private boolean hadTotem;
    private boolean wasLow;

    public Notifications() {
        super("notifications", "Notifications", "On-screen event messages", Category.MISC);
    }

    public void module(String name, boolean on) {
        if (isEnabled() && modules.get()) Notify.push(Lang.t(name) + ": " + Lang.t(on ? "ON" : "OFF"));
    }

    public void killed(String name) {
        if (isEnabled() && kills.get()) Notify.push(Lang.t("Target killed") + ": " + name);
    }

    @Override protected void onDisable() { onWorldChange(); }

    @Override
    public void onWorldChange() {
        hadTotem = false;
        wasLow = false;
        Notify.clear();
    }

    @Override
    public void tick(MinecraftClient client) {
        boolean has = client.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
        // Leaving the offhand with no screen open means it was consumed.
        if (hadTotem && !has && client.currentScreen == null && totem.get()) Notify.push(Lang.t("Totem used"));
        hadTotem = has;
        boolean low = client.player.isAlive() && client.player.getHealth() <= threshold.get();
        if (low && !wasLow && lowHealth.get()) Notify.push(Lang.t("Low health"));
        wasLow = low;
    }

    @Override
    public void render(MinecraftClient client, DrawContext context, float tickDelta) {
        int y = 4;
        for (var entries = Notify.current(); entries.hasNext(); y += 15) {
            String text = entries.next().text();
            int x = context.getScaledWindowWidth() - client.textRenderer.getWidth(text) - 12;
            context.fill(x, y, context.getScaledWindowWidth() - 4, y + 13, 0xB0101014);
            context.drawText(client.textRenderer, text, x + 4, y + 3, 0xFFFFFFFF, true);
        }
    }
}
