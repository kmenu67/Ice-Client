package khangdz.kxhclient.util;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;

/** Item helpers shared by the tool, weapon and inventory modules. */
public final class Items2 {
    private Items2() { }

    public static String id(ItemStack stack) {
        return Registries.ITEM.getId(stack.getItem()).getPath();
    }

    /** Hotbar slot that mines the block fastest, or -1 if nothing beats the held item. */
    public static int bestTool(PlayerInventory inventory, BlockState state) {
        int best = -1;
        float bestScore = score(inventory.getStack(inventory.getSelectedSlot()), state);
        for (int slot = 0; slot < 9; slot++) {
            float score = score(inventory.getStack(slot), state);
            if (score > bestScore) {
                bestScore = score;
                best = slot;
            }
        }
        return best;
    }

    private static float score(ItemStack stack, BlockState state) {
        float speed = stack.getMiningSpeedMultiplier(state);
        // A tool that actually drops the block always wins.
        return state.isToolRequired() && stack.isSuitableFor(state) ? speed + 1000 : speed;
    }

    /** Higher is better; 0 means not a melee weapon. */
    public static int weaponScore(ItemStack stack) {
        String id = id(stack);
        int type = id.endsWith("_sword") ? 30 : id.equals("mace") ? 20 : id.endsWith("_axe") ? 10 : 0;
        return type == 0 ? 0 : type + material(id);
    }

    public static int material(String id) {
        if (id.startsWith("netherite")) return 6;
        if (id.startsWith("diamond")) return 5;
        if (id.startsWith("iron")) return 4;
        if (id.startsWith("copper")) return 3;
        if (id.startsWith("stone")) return 2;
        return 1;
    }
}
