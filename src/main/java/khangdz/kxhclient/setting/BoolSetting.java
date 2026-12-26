package khangdz.kxhclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class BoolSetting extends Setting {
    private boolean value;
    private BooleanSupplier source;
    private Consumer<Boolean> target;

    public BoolSetting(String id, String name, boolean value) {
        super(id, name);
        this.value = value;
    }

    /** A switch over state stored elsewhere. */
    public static BoolSetting bound(String name, BooleanSupplier source, Consumer<Boolean> target) {
        BoolSetting setting = new BoolSetting(name, name, false);
        setting.source = source;
        setting.target = target;
        return setting;
    }

    public boolean get() { return source == null ? value : source.getAsBoolean(); }

    public void set(boolean v) {
        if (target == null) value = v; else target.accept(v);
    }

    @Override public JsonElement toJson() { return source == null ? new JsonPrimitive(value) : null; }

    @Override public void fromJson(JsonElement json) {
        if (json.getAsJsonPrimitive().isBoolean()) set(json.getAsBoolean());
    }
}
