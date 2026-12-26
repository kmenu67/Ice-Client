package khangdz.kxhclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** RGB color without alpha. */
public final class ColorSetting extends Setting {
    private int rgb;

    public ColorSetting(String id, String name, int rgb) {
        super(id, name);
        this.rgb = rgb & 0xFFFFFF;
    }

    public int get() { return rgb; }
    public int argb() { return 0xFF000000 | rgb; }
    public void set(int v) { rgb = v & 0xFFFFFF; }
    @Override public JsonElement toJson() { return new JsonPrimitive(rgb); }
    @Override public void fromJson(JsonElement json) { set(json.getAsInt()); }
}
