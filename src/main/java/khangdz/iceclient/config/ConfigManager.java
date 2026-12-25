package khangdz.iceclient.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import khangdz.iceclient.gui.components.Theme;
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
    private static final int VERSION = 3;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("iceclient.json");
    private final ModuleManager modules;
    private int saveIn;

    public ConfigManager(ModuleManager modules) {
        this.modules = modules;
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
        int version = 1;
        try {
            if (root.has("version")) version = root.get("version").getAsInt();
        } catch (RuntimeException e) {
            LOG.warn("Unreadable config version");
        }
        boolean old = version < VERSION;
        if (old) {
            try {
                Files.copy(file, file.resolveSibling("iceclient.json.v" + version + ".bak"),
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                LOG.error("Could not back up the old config", e);
            }
            if (version < 2) migrateFromV1(root);
            migrateFromV2(root);
        }
        JsonObject gui = child(root, "gui");
        try {
            if (gui.has("theme")) Theme.select(gui.get("theme").getAsString());
            if (gui.has("vertical")) Theme.setVertical(gui.get("vertical").getAsBoolean());
        } catch (RuntimeException e) {
            LOG.warn("Ignoring invalid GUI settings");
        }
        for (Module module : modules.all()) {
            JsonObject json = child(child(root, "modules"), module.id);
            read(module.settings(), child(json, "settings"));
            JsonElement enabled = json.get("enabled");
            if (module.persistsEnabled() && enabled != null && enabled.isJsonPrimitive()) module.setEnabled(enabled.getAsBoolean());
        }
        if (old) save();
    }

    /** 1.0.x kept HUD elements under "hud"; they are Misc modules now. */
    private static void migrateFromV1(JsonObject root) {
        JsonObject moduleJson = child(root, "modules");
        root.add("modules", moduleJson);
        JsonObject hud = child(root, "hud");
        for (String id : new String[] {"coordinates", "fps", "keystrokes"}) {
            if (!hud.has(id)) continue;
            JsonObject settings = child(hud, id);
            JsonObject module = new JsonObject();
            JsonElement visible = settings.get("visible");
            module.add("enabled", visible != null ? visible : new com.google.gson.JsonPrimitive(true));
            module.add("settings", settings);
            moduleJson.add(id, module);
        }
        root.remove("hud");
        // 4 was the old Auto Totem default; other values were chosen by the player and are kept.
        JsonObject totem = child(child(moduleJson, "auto_totem"), "settings");
        JsonElement delay = totem.get("delay");
        if (delay != null && delay.isJsonPrimitive() && delay.getAsString().startsWith("4")) {
            totem.addProperty("delay", 0);
        }
    }

    /** 1.1.0 had one Xray; containers and other blocks now have their own module. */
    private static void migrateFromV2(JsonObject root) {
        JsonObject moduleJson = child(root, "modules");
        JsonObject xray = child(moduleJson, "xray");
        if (!xray.has("settings") || moduleJson.has("block_xray")) return;
        JsonObject old = child(xray, "settings");
        JsonObject settings = new JsonObject();
        for (String id : new String[] {"distance", "limit", "far_size"}) {
            if (old.has(id)) settings.add(id, old.get(id));
        }
        boolean anyBlock = false;
        for (String id : new String[] {"chest", "ender_chest", "shulker", "armor_stand", "spawner"}) {
            JsonElement value = old.remove(id);
            if (value != null) settings.add(id, value);
            anyBlock |= value == null || value.getAsString().equals("true");
        }
        JsonElement enabled = xray.get("enabled");
        JsonObject block = new JsonObject();
        block.addProperty("enabled", anyBlock && enabled != null && enabled.getAsString().equals("true"));
        block.add("settings", settings);
        moduleJson.add("block_xray", block);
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
            json.addProperty("enabled", module.persistsEnabled() && module.isEnabled());
            json.add("settings", write(module.settings()));
            moduleJson.add(module.id, json);
        }
        JsonObject gui = new JsonObject();
        gui.addProperty("theme", Theme.name(Theme.index()));
        gui.addProperty("vertical", Theme.vertical());
        JsonObject root = new JsonObject();
        root.addProperty("version", VERSION);
        root.add("gui", gui);
        root.add("modules", moduleJson);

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
