package khangdz.kxhclient.module.misc;

import khangdz.kxhclient.KxhClient;
import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.ActionSetting;
import net.minecraft.client.MinecraftClient;

/** Saves and loads up to three sets of module settings. */
public final class Profiles extends Module {
    public Profiles() {
        super("profiles", "Profiles", "Save and switch setups", Category.MISC);
        add(new ActionSetting("Import old config", KxhClient::importOldConfig));
        for (int i = 1; i <= 3; i++) {
            int slot = i;
            add(new ActionSetting("Save profile " + i, () -> KxhClient.saveProfile(slot)));
            add(new ActionSetting("Load profile " + i, () -> KxhClient.loadProfile(slot)));
        }
    }

    @Override public boolean toggleable() { return false; }
    @Override public boolean persistsEnabled() { return false; }
}
