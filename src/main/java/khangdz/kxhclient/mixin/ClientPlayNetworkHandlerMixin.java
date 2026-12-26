package khangdz.kxhclient.mixin;

import khangdz.kxhclient.KxhClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.SetPlayerInventoryS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** TAIL is only reached on the client thread, after the packet has been applied. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {
    @Inject(method = "onScreenHandlerSlotUpdate", at = @At("TAIL"))
    private void kxhclient$slot(ScreenHandlerSlotUpdateS2CPacket packet, CallbackInfo info) {
        KxhClient.onInventoryPacket();
    }

    @Inject(method = "onInventory", at = @At("TAIL"))
    private void kxhclient$inventory(InventoryS2CPacket packet, CallbackInfo info) {
        KxhClient.onInventoryPacket();
    }

    @Inject(method = "onSetPlayerInventory", at = @At("TAIL"))
    private void kxhclient$playerInventory(SetPlayerInventoryS2CPacket packet, CallbackInfo info) {
        KxhClient.onInventoryPacket();
    }
}
