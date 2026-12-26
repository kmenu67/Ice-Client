package khangdz.kxhclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.function.DoubleSupplier;

public final class NumberSetting extends Setting {
    public final double min;
    public final double step;
    private final double hardMax;
    private DoubleSupplier dynamicMax;
    private double value;

    public NumberSetting(String id, String name, double value, double min, double max, double step) {
        super(id, name);
        this.value = value;
        this.min = min;
        this.hardMax = max;
        this.step = step;
    }

    /** Extra upper limit evaluated at use time; the stored choice is kept. */
    public NumberSetting limitedBy(DoubleSupplier supplier) {
        dynamicMax = supplier;
        return this;
    }

    public double max() {
        return dynamicMax == null ? hardMax : Math.max(min, Math.min(hardMax, dynamicMax.getAsDouble()));
    }

    public double get() { return Math.min(value, max()); }
    public int intValue() { return (int) Math.round(get()); }

    public void set(double v) {
        if (!Double.isFinite(v)) return;
        double snapped = min + Math.round((v - min) / step) * step;
        value = Math.max(min, Math.min(max(), snapped));
    }

    @Override public JsonElement toJson() { return new JsonPrimitive(value); }

    @Override public void fromJson(JsonElement json) {
        double v = json.getAsDouble();
        if (Double.isFinite(v)) value = Math.max(min, Math.min(hardMax, v));
    }
}
