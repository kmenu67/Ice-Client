package khangdz.iceclient.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import khangdz.iceclient.hud.HudManager;
import khangdz.iceclient.hud.HudWidget;
import khangdz.iceclient.module.Module;
import khangdz.iceclient.module.ModuleManager;
import khangdz.iceclient.setting.Setting;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

public final class ConfigManager {
    private static final Logger LOG = LoggerFactory.getLogger("ICE CLIENT");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("iceclient.json");
    private final ModuleManager modules;
    private final HudManager hud;
    private int saveIn;

    public ConfigManager(ModuleManager modules, HudManager hud) {
        this.modules = modules;
        this.hud = hud;
    }

    /** Saves shortly after the last change, so slider drags do not write every frame. */
    public void markDirty() { saveIn = 20; }

    public void tick() {
        if (saveIn > 0 && --saveIn == 0) save();
    }

    public void load() {
        if (!Files.exists(file)) {
            save();
            return;
        }
        JsonObject root;
        try {
            root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            LOG.error("Could not read config, using defaults", e);
            return;
        } catch (RuntimeException e) {
            LOG.error("Config is corrupted; keeping a copy and using defaults", e);
            try {
                Files.move(file, file.resolveSibling("iceclient.json.corrupt"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException move) {
                LOG.error("Could not back up the config", move);
            }
            save();
            return;
        }
        for (Module module : modules.all()) {
            JsonObject json = child(child(root, "modules"), module.id);
            read(module.settings(), child(json, "settings"));
            JsonElement enabled = json.get("enabled");
            if (enabled != null && enabled.isJsonPrimitive()) module.setEnabled(enabled.getAsBoolean());
        }
        for (HudWidget widget : hud.widgets()) read(widget.settings(), child(child(root, "hud"), widget.id));
    }

    private static JsonObject child(JsonObject parent, String key) {
        JsonElement element = parent.get(key);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
    }

    private static void read(List<Setting> settings, JsonObject json) {
        for (Setting setting : settings) {
            JsonElement value = json.get(setting.id);
            if (value == null || !value.isJsonPrimitive()) continue;
            try {
                setting.fromJson(value);
            } catch (RuntimeException e) {
                LOG.warn("Ignoring invalid value for {}", setting.id);
            }
        }
    }

    private static JsonObject write(List<Setting> settings) {
        JsonObject json = new JsonObject();
        for (Setting setting : settings) {
            JsonElement value = setting.toJson();
            if (value != null) json.add(setting.id, value);
        }
        return json;
    }

    public void save() {
        saveIn = 0;
        JsonObject moduleJson = new JsonObject();
        for (Module module : modules.all()) {
            JsonObject json = new JsonObject();
            json.addProperty("enabled", module.isEnabled());
            json.add("settings", write(module.settings()));
            moduleJson.add(module.id, json);
        }
        JsonObject hudJson = new JsonObject();
        for (HudWidget widget : hud.widgets()) hudJson.add(widget.id, write(widget.settings()));
        JsonObject root = new JsonObject();
        root.add("modules", moduleJson);
        root.add("hud", hudJson);

        Path temp = file.resolveSibling("iceclient.json.tmp");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(temp, GSON.toJson(root), StandardCharsets.UTF_8);
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOG.error("Could not save config", e);
        }
    }
}
