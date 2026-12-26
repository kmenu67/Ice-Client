package khangdz.kxhclient.setting;

import com.google.gson.JsonElement;

/** A button inside a settings panel. */
public final class ActionSetting extends Setting {
    private final Runnable action;

    public ActionSetting(String name, Runnable action) {
        super(name, name);
        this.action = action;
    }

    public void run() { action.run(); }
    @Override public JsonElement toJson() { return null; }
    @Override public void fromJson(JsonElement json) { }
}
