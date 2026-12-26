package khangdz.kxhclient.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import khangdz.kxhclient.gui.components.Theme;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.module.ModuleManager;
import khangdz.kxhclient.setting.Setting;
import khangdz.kxhclient.util.Friends;
import khangdz.kxhclient.util.Lang;
import khangdz.kxhclient.util.Notify;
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
    private static final Logger LOG = LoggerFactory.getLogger("KXH Client");
    private static final int VERSION = 5;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("kxhclient.json");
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

    /** Settings written before the rename, newest first. */
    private static final String[] OLD_FILES = {"iceclient.json", "iceclient.json.old"};

    public void importOld() {
        for (String name : OLD_FILES) {
            Path old = file.resolveSibling(name);
            if (!Files.exists(old)) continue;
            try {
                apply(JsonParser.parseString(Files.readString(old, StandardCharsets.UTF_8)).getAsJsonObject());
                save();
                Notify.push(Lang.t("Old config imported"));
                return;
            } catch (IOException | RuntimeException e) {
                LOG.warn("Could not read {}", name, e);
            }
        }
        Notify.push(Lang.t("No old config found"));
    }

    public void load() {
        if (!Files.exists(file)) {
            importOld(); // first start after the rename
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
                Files.move(file, file.resolveSibling("kxhclient.json.corrupt"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException move) {
                LOG.error("Could not back up the config", move);
            }
            save();
            return;
        }
        apply(root);
    }

    private void apply(JsonObject root) {
        JsonObject gui = child(root, "gui");
        try {
            if (gui.has("theme")) Theme.select(gui.get("theme").getAsString());
            if (gui.has("vertical")) Theme.setVertical(gui.get("vertical").getAsBoolean());
        } catch (RuntimeException e) {
            LOG.warn("Ignoring invalid GUI settings");
        }
        Friends.all().clear();
        JsonElement friends = root.get("friends");
        if (friends != null && friends.isJsonArray()) {
            for (JsonElement name : friends.getAsJsonArray()) {
                if (name.isJsonPrimitive()) Friends.set(name.getAsString(), true);
            }
        }
        for (Module module : modules.all()) {
            JsonObject json = child(child(root, "modules"), module.id);
            read(module.settings(), child(json, "settings"));
            JsonElement enabled = json.get("enabled");
            if (module.persistsEnabled() && enabled != null && enabled.isJsonPrimitive()) module.setEnabled(enabled.getAsBoolean());
        }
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

    private Path profile(int slot) {
        return file.resolveSibling("kxhclient-profile-" + slot + ".json");
    }

    public void saveProfile(int slot) {
        write(profile(slot));
        Notify.push(Lang.t("Profile saved"));
    }

    public void loadProfile(int slot) {
        try {
            Path source = profile(slot);
            if (!Files.exists(source)) source = file.resolveSibling("iceclient-profile-" + slot + ".json");
            JsonObject root = JsonParser.parseString(Files.readString(source, StandardCharsets.UTF_8))
                    .getAsJsonObject();
            apply(root);
            markDirty();
            Notify.push(Lang.t("Profile loaded"));
        } catch (IOException | RuntimeException e) {
            Notify.push(Lang.t("No saved profile"));
        }
    }

    public void save() {
        saveIn = 0;
        write(file);
    }

    private void write(Path destination) {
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
        JsonArray friendJson = new JsonArray();
        Friends.all().forEach(friendJson::add);
        root.add("friends", friendJson);

        Path temp = destination.resolveSibling(destination.getFileName() + ".tmp");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(temp, GSON.toJson(root), StandardCharsets.UTF_8);
            Files.move(temp, destination, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOG.error("Could not save config", e);
        }
    }
}
