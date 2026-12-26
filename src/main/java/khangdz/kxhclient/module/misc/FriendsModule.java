package khangdz.kxhclient.module.misc;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.setting.Setting;
import khangdz.kxhclient.util.Friends;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;

/** Settings list the online players; switched-on names are friends. */
public final class FriendsModule extends Module {
    public FriendsModule() {
        super("friends", "Friends", "Players that combat modules skip", Category.MISC);
    }

    @Override public boolean toggleable() { return false; }
    @Override public boolean persistsEnabled() { return false; }

    @Override
    public List<Setting> settings() {
        MinecraftClient client = MinecraftClient.getInstance();
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        names.addAll(Friends.all());
        if (client.getNetworkHandler() != null && client.player != null) {
            for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
                names.add(entry.getProfile().name());
            }
            names.remove(client.player.getName().getString());
        }
        List<Setting> list = new ArrayList<>();
        for (String name : names) list.add(BoolSetting.bound(name, () -> Friends.contains(name), v -> Friends.set(name, v)));
        return list;
    }
}
