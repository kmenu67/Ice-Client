package khangdz.kxhclient.module.player;

import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

/**
 * One swap at a time. The client shows a swap at once, long before the server has applied it, so a
 * second swap from the same slot during that window would move the totem back out on the server.
 * After a swap nothing else is sent until the round trip has passed or the server reports a totem pop.
 */
public final class AutoTotem extends Module {
    private static final int OFFHAND_BUTTON = 40;
    private static final int STORAGE_SIZE = 36;

    private final NumberSetting health = add(new NumberSetting("health", "Equip at health", 20, 1, 20, 1));
    private final NumberSetting delay = add(new NumberSetting("delay", "Delay (ticks)", 0, 0, 20, 1));
    private final BoolSetting backup = add(new BoolSetting("hand_backup", "Totem in main hand too", false));
    private final NumberSetting backupHealth =
            add(new NumberSetting("hand_health", "Main hand at health", 12, 1, 20, 1));

    private long ticks;
    private long lockedUntil;
    private int wait;
    private int previousSlot = -1;
    private boolean holding;
    private ClientPlayerEntity owner;

    public AutoTotem() {
        super("auto_totem", "Auto Totem", "Keeps a Totem of Undying in your offhand", Category.PLAYER);
    }

    /** True while a swap may still be travelling to the server. */
    public boolean isBusy() { return isEnabled() && ticks < lockedUntil; }

    /** True while the selected hotbar slot is being kept on a backup totem. */
    public boolean holdsMainHand() { return isEnabled() && holding; }

    @Override protected void onEnable() { onWorldChange(); }

    @Override
    protected void onDisable() {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player != null) releaseHand(player);
        onWorldChange();
    }

    @Override
    public void onWorldChange() {
        wait = 0;
        lockedUntil = 0;
        previousSlot = -1;
        holding = false;
        owner = null;
    }

    @Override
    public void tick(MinecraftClient client) {
        ticks++;
        if (client.player != owner) { // joined or respawned
            onWorldChange();
            owner = client.player;
        }
        keepBackup(client.player);
        if (wait > 0) {
            wait--;
            return;
        }
        equip(client);
    }

    /** The server has just consumed a totem, so it has applied everything sent before it. */
    public void onTotemPop(MinecraftClient client) {
        if (!isEnabled()) return;
        lockedUntil = 0;
        wait = delay.intValue();
    }

    /** Called on the client thread after the server changed inventory contents. */
    public void onInventoryPacket(MinecraftClient client) {
        if (isEnabled() && wait == 0) equip(client);
    }

    private void equip(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.interactionManager == null || ticks < lockedUntil) return;
        if (!player.isAlive() || player.isSpectator() || player.isCreative()) return;
        if (player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING) || player.getHealth() > health.get()) return;

        ScreenHandler handler = player.currentScreenHandler;
        int selected = player.getInventory().getSelectedSlot();
        Slot source = null;
        for (Slot slot : handler.slots) {
            if (slot.inventory != player.getInventory() || slot.getIndex() >= STORAGE_SIZE) continue;
            if (!slot.getStack().isOf(Items.TOTEM_OF_UNDYING)) continue;
            source = slot;
            if (!holding || slot.getIndex() != selected) break; // leave the backup totem in hand if possible
        }
        if (source == null) return;
        lockedUntil = ticks + roundTripTicks(client);
        client.interactionManager.clickSlot(handler.syncId, source.id, OFFHAND_BUTTON, SlotActionType.SWAP, player);
    }

    private static int roundTripTicks(MinecraftClient client) {
        var entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
        return 3 + (entry == null ? 0 : Math.min(entry.getLatency(), 2000) / 50);
    }

    /**
     * A totem in the main hand also saves you, and covers the gap while the offhand is being
     * refilled. It has to be selected before the hit, so it works by health, not by reaction.
     */
    private void keepBackup(ClientPlayerEntity player) {
        if (!backup.get() || !player.isAlive() || player.getHealth() > backupHealth.get()) {
            releaseHand(player);
            return;
        }
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < 9; slot++) {
            if (!inventory.getStack(slot).isOf(Items.TOTEM_OF_UNDYING)) continue;
            if (!holding) previousSlot = inventory.getSelectedSlot();
            holding = true;
            inventory.setSelectedSlot(slot);
            return;
        }
        releaseHand(player);
    }

    private void releaseHand(ClientPlayerEntity player) {
        if (holding && previousSlot >= 0) player.getInventory().setSelectedSlot(previousSlot);
        holding = false;
        previousSlot = -1;
    }
}
