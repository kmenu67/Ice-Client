package khangdz.kxhclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** A mode shown on one row; tapping it moves to the next option. */
public final class CycleSetting extends Setting {
    public final String[] options;
    private int index;

    public CycleSetting(String id, String name, int index, String... options) {
        super(id, name);
        this.options = options;
        this.index = index;
    }

    public int get() { return index; }
    public String value() { return options[index]; }
    public void next() { index = (index + 1) % options.length; }
    @Override public JsonElement toJson() { return new JsonPrimitive(index); }

    @Override public void fromJson(JsonElement json) {
        int value = json.getAsInt();
        if (value >= 0 && value < options.length) index = value;
    }
}
