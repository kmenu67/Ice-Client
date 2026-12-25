package khangdz.iceclient.module;

import khangdz.iceclient.setting.KeySetting;
import khangdz.iceclient.setting.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    public final String id;
    public final String name;
    public final String description;
    public final Category category;
    private final List<Setting> settings = new ArrayList<>();
    private final KeySetting key = new KeySetting();
    private boolean enabled;

    protected Module(String id, String name, String description, Category category) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = category;
        settings.add(key);
    }

    protected <T extends Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    public List<Setting> settings() { return settings; }
    public KeySetting key() { return key; }
    /** False for entries that only hold settings. */
    public boolean toggleable() { return true; }

    /** False for modules that must always start switched off. */
    public boolean persistsEnabled() { return true; }

    public boolean isEnabled() { return enabled; }

    public void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        if (value) onEnable(); else onDisable();
    }

    protected void onEnable() { }
    protected void onDisable() { }

    /** Called only while enabled and in a world. */
    public void tick(MinecraftClient client) { }

    public void render(MinecraftClient client, DrawContext context, float tickDelta) { }

    /** Drops anything tied to the previous world. */
    public void onWorldChange() { }
}
