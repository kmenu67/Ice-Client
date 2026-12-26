package khangdz.kxhclient.module;

import khangdz.kxhclient.setting.KeySetting;
import khangdz.kxhclient.setting.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public abstract class Module {
    public final String id;
    public final String name;
    public final String description;
    public final Category category;
    private final List<Setting> settings = new ArrayList<>();
    private final KeySetting key = new KeySetting();
    private boolean enabled;
    private Consumer<Module> listener;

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
    void listen(Consumer<Module> value) { listener = value; }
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
        if (listener != null) listener.accept(this);
    }

    protected void onEnable() { }
    protected void onDisable() { }

    /** Called only while enabled and in a world. */
    public void tick(MinecraftClient client) { }

    public void render(MinecraftClient client, DrawContext context, float tickDelta) { }

    /** Drops anything tied to the previous world. */
    public void onWorldChange() { }
}
