package khangdz.iceclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** One value picked from a list. */
public final class ChoiceSetting extends Setting {
    public final String[] options;
    private final IntSupplier get;
    private final IntConsumer set;

    public ChoiceSetting(String id, String name, String[] options, IntSupplier get, IntConsumer set) {
        super(id, name);
        this.options = options;
        this.get = get;
        this.set = set;
    }

    public int get() { return get.getAsInt(); }
    public void set(int value) { set.accept(value); }
    @Override public JsonElement toJson() { return new JsonPrimitive(get()); }
    @Override public void fromJson(JsonElement json) { set(json.getAsInt()); }
}
