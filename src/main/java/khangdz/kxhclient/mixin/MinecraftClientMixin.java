package khangdz.kxhclient.mixin;

import khangdz.kxhclient.KxhClient;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    /** Vanilla cancels breaking progress when the attack key is up; skip that while Auto Mine works. */
    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void kxhclient$keepMining(boolean breaking, CallbackInfo info) {
        if (!breaking && KxhClient.isAutoMining()) info.cancel();
    }
}
