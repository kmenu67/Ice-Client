package khangdz.iceclient.mixin;

import khangdz.iceclient.IceClient;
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
    private void iceclient$slot(ScreenHandlerSlotUpdateS2CPacket packet, CallbackInfo info) {
        IceClient.onInventoryPacket();
    }

    @Inject(method = "onInventory", at = @At("TAIL"))
    private void iceclient$inventory(InventoryS2CPacket packet, CallbackInfo info) {
        IceClient.onInventoryPacket();
    }

    @Inject(method = "onSetPlayerInventory", at = @At("TAIL"))
    private void iceclient$playerInventory(SetPlayerInventoryS2CPacket packet, CallbackInfo info) {
        IceClient.onInventoryPacket();
    }
}
