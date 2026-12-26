package khangdz.kxhclient.module.player;

import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.util.Items2;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

/** While you hold attack on a block, switches to the fastest hotbar tool. */
public final class AutoTool extends Module {
    private final BoolSetting swapBack = add(new BoolSetting("swap_back", "Swap back", true));
    private int previousSlot = -1;

    public AutoTool() {
        super("auto_tool", "Auto Tool", "Picks the best tool while you mine", Category.PLAYER);
    }

    @Override protected void onDisable() { restore(MinecraftClient.getInstance()); }
    @Override public void onWorldChange() { previousSlot = -1; }

    private void restore(MinecraftClient client) {
        if (previousSlot >= 0 && swapBack.get() && client.player != null) {
            client.player.getInventory().setSelectedSlot(previousSlot);
        }
        previousSlot = -1;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.currentScreen != null || !client.options.attackKey.isPressed()
                || !(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            restore(client);
            return;
        }
        int slot = Items2.bestTool(client.player.getInventory(), client.world.getBlockState(hit.getBlockPos()));
        if (slot >= 0) {
            if (previousSlot < 0) previousSlot = client.player.getInventory().getSelectedSlot();
            client.player.getInventory().setSelectedSlot(slot);
        }
    }
}
