package khangdz.kxhclient.mixin;

import khangdz.kxhclient.KxhClient;
import khangdz.kxhclient.module.visual.FreeCam;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void kxhclient$hand(float tickProgress, boolean sleeping, Matrix4f matrix, CallbackInfo info) {
        if (FreeCam.active() != null) info.cancel();
    }

    // View bobbing and hurt tilt would make HUD-projected boxes drift away from their blocks.
    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void kxhclient$bob(MatrixStack matrices, float tickProgress, CallbackInfo info) {
        if (KxhClient.needsStableView()) info.cancel();
    }

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void kxhclient$tilt(MatrixStack matrices, float tickProgress, CallbackInfo info) {
        if (KxhClient.needsStableView()) info.cancel();
    }
}
