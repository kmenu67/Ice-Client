package khangdz.iceclient.module;

import khangdz.iceclient.module.combat.AutoCrystal;
import khangdz.iceclient.module.combat.KillAura;
import khangdz.iceclient.module.player.AutoTotem;
import khangdz.iceclient.module.visual.PlayerEsp;
import khangdz.iceclient.module.visual.Xray;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public final class ModuleManager {
    private static final Logger LOG = LoggerFactory.getLogger("ICE CLIENT");
    private final List<Module> modules = List.of(new AutoTotem(), new KillAura(), new AutoCrystal(), new Xray(), new PlayerEsp());
    private Object lastWorld;

    public List<Module> all() { return modules; }

    public void tick(MinecraftClient client) {
        if (client.world != lastWorld) {
            lastWorld = client.world;
            for (Module m : modules) m.onWorldChange();
        }
        if (client.world == null || client.player == null || client.interactionManager == null) return;
        for (Module m : modules) {
            if (!m.isEnabled()) continue;
            try {
                m.tick(client);
            } catch (RuntimeException e) {
                LOG.error("Disabling {} after an error", m.name, e);
                m.setEnabled(false);
            }
        }
    }

    public void render(MinecraftClient client, DrawContext context, float tickDelta) {
        // A world may have changed since the last tick: never draw stale data.
        if (client.world != lastWorld) return;
        for (Module m : modules) {
            if (m.isEnabled()) m.render(client, context, tickDelta);
        }
    }
}
