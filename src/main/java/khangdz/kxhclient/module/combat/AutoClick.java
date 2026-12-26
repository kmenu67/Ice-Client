package khangdz.kxhclient.module.combat;

import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.setting.NumberSetting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Registers ordinary presses of the attack key, which the game handles like real clicks. Nothing is
 * ever held down, so there is no button to release and the real mouse keeps working.
 */
public final class AutoClick extends Module {
    private final NumberSetting minCps = add(new NumberSetting("min_cps", "Min CPS", 8, 1, 20, 1));
    private final NumberSetting maxCps = add(new NumberSetting("max_cps", "Max CPS", 12, 1, 20, 1));
    private final BoolSetting random = add(new BoolSetting("random", "Random interval", true));
    private long nextClick;

    public AutoClick() {
        super("auto_click", "Auto Click", "Clicks the left mouse button for you", Category.COMBAT);
    }

    @Override protected void onEnable() { nextClick = 0; }
    @Override public void onWorldChange() { nextClick = 0; }

    @Override
    public void tick(MinecraftClient client) {
        if (client.currentScreen != null || !client.isWindowFocused() || client.player.isSpectator()
                || !client.player.isAlive() || client.player.isUsingItem()) {
            nextClick = 0;
            return;
        }
        long now = System.nanoTime();
        if (nextClick == 0 || now - nextClick > 250_000_000L) nextClick = now; // no catching up after a stall
        // One click per tick at most, so 20 CPS is the ceiling.
        if (now < nextClick) return;
        KeyBinding.onKeyPressed(KeyBindingHelper.getBoundKeyOf(client.options.attackKey));
        double low = Math.min(minCps.get(), maxCps.get()), high = Math.max(minCps.get(), maxCps.get());
        double cps = random.get() && high > low ? ThreadLocalRandom.current().nextDouble(low, high) : high;
        nextClick += (long) (1_000_000_000L / cps);
    }
}
