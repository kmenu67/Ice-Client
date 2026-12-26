package khangdz.kxhclient.module.player;

import java.util.function.ToIntFunction;
import khangdz.kxhclient.KxhClient;
import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.NumberSetting;
import khangdz.kxhclient.util.Items2;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;

/** Keeps chosen kinds of item in chosen hotbar slots. It only swaps and never drops anything. */
public final class InventoryManager extends Module {
    private static final int INTERVAL = 10;

    private record Rule(NumberSetting slot, ToIntFunction<ItemStack> score) { }

    private final Rule[] rules = {
            rule("weapon_slot", "Weapon slot (0 = off)", Items2::weaponScore),
            rule("pickaxe_slot", "Pickaxe slot (0 = off)", s -> toolScore(s, "_pickaxe")),
            rule("axe_slot", "Axe slot (0 = off)", s -> toolScore(s, "_axe")),
            rule("food_slot", "Food slot (0 = off)", s -> s.contains(DataComponentTypes.FOOD) ? s.getCount() : 0),
    };
    private int wait;

    public InventoryManager() {
        super("inventory_manager", "Inventory Manager", "Keeps items in your chosen hotbar slots", Category.PLAYER);
    }

    private Rule rule(String id, String name, ToIntFunction<ItemStack> score) {
        return new Rule(add(new NumberSetting(id, name, 0, 0, 9, 1)), score);
    }

    private static int toolScore(ItemStack stack, String suffix) {
        String id = Items2.id(stack);
        return id.endsWith(suffix) ? Items2.material(id) : 0;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (++wait < INTERVAL) return;
        wait = 0;
        ClientPlayerEntity player = client.player;
        ScreenHandler handler = player.playerScreenHandler;
        if (KxhClient.totemSwapPending() || client.currentScreen != null || player.currentScreenHandler != handler || player.isUsingItem()
                || client.options.attackKey.isPressed() || !handler.getCursorStack().isEmpty()) return;
        for (Rule rule : rules) {
            int hotbar = rule.slot().intValue() - 1;
            if (hotbar < 0) continue;
            int best = rule.score().applyAsInt(player.getInventory().getStack(hotbar));
            int from = -1;
            // Screen slots 9-35 are the main inventory, 36-44 the hotbar.
            for (int slot = 9; slot <= 44; slot++) {
                if (claimed(slot - 36)) continue;
                int score = rule.score().applyAsInt(handler.getSlot(slot).getStack());
                if (score > best) {
                    best = score;
                    from = slot;
                }
            }
            if (from >= 0) {
                client.interactionManager.clickSlot(handler.syncId, from, hotbar, SlotActionType.SWAP, player);
                return; // one swap per interval
            }
        }
    }

    /** Hotbar slots assigned to a rule are left where they are. */
    private boolean claimed(int hotbar) {
        for (Rule rule : rules) {
            if (rule.slot().intValue() - 1 == hotbar) return true;
        }
        return false;
    }
}
