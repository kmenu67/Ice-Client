package khangdz.iceclient.module.player;

import khangdz.iceclient.module.Category;
import khangdz.iceclient.module.Module;
import khangdz.iceclient.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;

public final class AutoTotem extends Module {
    private static final int OFFHAND_BUTTON = 40;
    private final NumberSetting health = add(new NumberSetting("health", "Equip at health", 20, 1, 20, 1));
    private final NumberSetting delay = add(new NumberSetting("delay", "Delay (ticks)", 4, 1, 20, 1));
    private int cooldown;

    public AutoTotem() {
        super("auto_totem", "Auto Totem", "Keeps a Totem of Undying in your offhand", Category.PLAYER);
    }

    @Override protected void onEnable() { cooldown = 0; }
    @Override public void onWorldChange() { cooldown = 0; }

    @Override
    public void tick(MinecraftClient client) {
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        ClientPlayerEntity player = client.player;
        if (!player.isAlive() || player.isSpectator()) return;
        // Never touch slots while a container or inventory is open.
        if (client.currentScreen instanceof HandledScreen<?>) return;
        ScreenHandler handler = player.playerScreenHandler;
        if (player.currentScreenHandler != handler || !handler.getCursorStack().isEmpty()) return;
        if (player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) return;
        if (player.getHealth() > health.get()) return;

        // Player screen handler: 9-35 main inventory, 36-44 hotbar.
        for (int slot = 9; slot <= 44; slot++) {
            if (handler.getSlot(slot).getStack().isOf(Items.TOTEM_OF_UNDYING)) {
                client.interactionManager.clickSlot(handler.syncId, slot, OFFHAND_BUTTON, SlotActionType.SWAP, player);
                cooldown = delay.intValue();
                return;
            }
        }
        cooldown = 10; // no totem: check again later
    }
}
