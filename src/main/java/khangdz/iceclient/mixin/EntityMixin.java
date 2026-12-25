package khangdz.iceclient.mixin;

import khangdz.iceclient.module.visual.FreeCam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void iceclient$look(double deltaX, double deltaY, CallbackInfo info) {
        FreeCam camera = FreeCam.active();
        if (camera != null && (Object) this == MinecraftClient.getInstance().player) {
            camera.look(deltaX, deltaY);
            info.cancel();
        }
    }
}
