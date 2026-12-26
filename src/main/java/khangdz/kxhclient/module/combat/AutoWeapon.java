package khangdz.kxhclient.module.combat;

import khangdz.kxhclient.KxhClient;
import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.util.Items2;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.hit.EntityHitResult;

/** When you attack an entity yourself, switches to the best sword, mace or axe in the hotbar. */
public final class AutoWeapon extends Module {
    private final BoolSetting swapBack = add(new BoolSetting("swap_back", "Swap back", true));
    private int previousSlot = -1;
    private int idle;

    public AutoWeapon() {
        super("auto_weapon", "Auto Weapon", "Picks the best weapon when you attack", Category.COMBAT);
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
        if (client.currentScreen != null || client.player.isUsingItem() || KxhClient.totemHoldsHand() || !client.options.attackKey.isPressed()
                || !(client.crosshairTarget instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof LivingEntity)) {
            if (++idle > 20) restore(client);
            return;
        }
        idle = 0;
        PlayerInventory inventory = client.player.getInventory();
        int best = inventory.getSelectedSlot();
        for (int slot = 0; slot < 9; slot++) {
            if (Items2.weaponScore(inventory.getStack(slot)) > Items2.weaponScore(inventory.getStack(best))) best = slot;
        }
        if (best != inventory.getSelectedSlot()) {
            if (previousSlot < 0) previousSlot = inventory.getSelectedSlot();
            inventory.setSelectedSlot(best);
        }
    }
}
