package khangdz.iceclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class BoolSetting extends Setting {
    private boolean value;

    public BoolSetting(String id, String name, boolean value) {
        super(id, name);
        this.value = value;
    }

    public boolean get() { return value; }
    public void set(boolean v) { value = v; }
    @Override public JsonElement toJson() { return new JsonPrimitive(value); }

    @Override public void fromJson(JsonElement json) {
        if (json.getAsJsonPrimitive().isBoolean()) value = json.getAsBoolean();
    }
}
