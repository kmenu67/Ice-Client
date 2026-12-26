package khangdz.kxhclient.module.player;

import java.util.Set;
import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.setting.NumberSetting;
import khangdz.kxhclient.util.Items2;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;

/** Eats hotbar food when hunger is low. */
public final class AutoEat extends Module {
    private static final Set<String> HARMFUL = Set.of("rotten_flesh", "spider_eye", "poisonous_potato",
            "pufferfish", "chorus_fruit", "suspicious_stew", "chicken");

    private final NumberSetting hunger = add(new NumberSetting("hunger", "Eat at hunger", 14, 1, 19, 1));
    private final BoolSetting golden = add(new BoolSetting("golden", "Eat golden apples", false));
    private int previousSlot = -1;
    private boolean eating;

    public AutoEat() {
        super("auto_eat", "Auto Eat", "Eats when you get hungry", Category.PLAYER);
    }

    @Override protected void onDisable() { stop(MinecraftClient.getInstance()); }

    @Override
    public void onWorldChange() {
        if (eating) MinecraftClient.getInstance().options.useKey.setPressed(false);
        eating = false;
        previousSlot = -1;
    }

    private void stop(MinecraftClient client) {
        if (eating) client.options.useKey.setPressed(false);
        if (previousSlot >= 0 && client.player != null) client.player.getInventory().setSelectedSlot(previousSlot);
        eating = false;
        previousSlot = -1;
    }

    private int foodSlot(ClientPlayerEntity player) {
        int best = -1, nutrition = 0;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            FoodComponent food = stack.get(DataComponentTypes.FOOD);
            if (food == null) continue;
            String id = Items2.id(stack);
            if (HARMFUL.contains(id) || !golden.get() && id.contains("golden_apple")) continue;
            if (food.nutrition() > nutrition) {
                nutrition = food.nutrition();
                best = slot;
            }
        }
        return best;
    }

    @Override
    public void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (eating) {
            // Finished, interrupted, or the food slot changed.
            if (!player.isUsingItem() || client.currentScreen != null) stop(client);
            return;
        }
        if (client.currentScreen != null || !player.isAlive() || player.isCreative() || player.isSpectator()
                || player.isUsingItem() || player.getHungerManager().getFoodLevel() > hunger.get()) return;
        int slot = foodSlot(player);
        if (slot < 0) return;
        previousSlot = player.getInventory().getSelectedSlot();
        player.getInventory().setSelectedSlot(slot);
        if (client.interactionManager.interactItem(player, Hand.MAIN_HAND).isAccepted()) {
            client.options.useKey.setPressed(true); // vanilla stops eating when the key is up
            eating = true;
        } else {
            stop(client);
        }
    }
}
