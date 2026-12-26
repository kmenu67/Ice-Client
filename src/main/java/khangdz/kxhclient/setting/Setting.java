package khangdz.kxhclient.setting;

import com.google.gson.JsonElement;

public abstract class Setting {
    public final String id;
    public final String name;

    protected Setting(String id, String name) {
        this.id = id;
        this.name = name;
    }

    /** Returns null when there is nothing to persist. */
    public abstract JsonElement toJson();

    public abstract void fromJson(JsonElement json);
}
