package khangdz.kxhclient.module.player;

import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

/**
 * Checks every tick and also right after each inventory packet from the server. If the server
 * rejects a swap it resends the slots, which leads to a new attempt.
 */
public final class AutoTotem extends Module {
    private static final int OFFHAND_BUTTON = 40;
    private static final int STORAGE_SIZE = 36;
    private final NumberSetting health = add(new NumberSetting("health", "Equip at health", 20, 1, 20, 1));
    private final NumberSetting delay = add(new NumberSetting("delay", "Delay (ticks)", 0, 0, 20, 1));
    private long ticks;
    private long lastClick = -1;
    private int wait;
    private ClientPlayerEntity owner;

    public AutoTotem() {
        super("auto_totem", "Auto Totem", "Keeps a Totem of Undying in your offhand", Category.PLAYER);
    }

    @Override protected void onEnable() { onWorldChange(); }
    @Override protected void onDisable() { onWorldChange(); }

    @Override
    public void onWorldChange() {
        wait = 0;
        lastClick = -1;
        owner = null;
    }

    @Override
    public void tick(MinecraftClient client) {
        ticks++;
        if (client.player != owner) { // respawned: forget the old player's delay
            owner = client.player;
            wait = 0;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        equip(client);
    }

    /** Called on the client thread after the server changed inventory contents. */
    public void onInventoryPacket(MinecraftClient client) {
        if (isEnabled() && wait == 0) equip(client);
    }

    private void equip(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.interactionManager == null || ticks == lastClick) return;
        if (!player.isAlive() || player.isSpectator() || player.isCreative()) return;
        if (player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING) || player.getHealth() > health.get()) return;

        // The open handler may be a chest or other container; it still holds the player's slots.
        ScreenHandler handler = player.currentScreenHandler;
        for (Slot slot : handler.slots) {
            if (slot.inventory != player.getInventory() || slot.getIndex() >= STORAGE_SIZE) continue;
            if (!slot.getStack().isOf(Items.TOTEM_OF_UNDYING)) continue;
            lastClick = ticks;
            wait = delay.intValue();
            client.interactionManager.clickSlot(handler.syncId, slot.id, OFFHAND_BUTTON, SlotActionType.SWAP, player);
            return;
        }
    }
}
