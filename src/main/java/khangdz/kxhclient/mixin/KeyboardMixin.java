package khangdz.kxhclient.mixin;

import khangdz.kxhclient.KxhClient;
import net.minecraft.client.Keyboard;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
public abstract class KeyboardMixin {
    @Inject(method = "onKey", at = @At("HEAD"))
    private void kxhclient$onKey(long window, int action, KeyInput input, CallbackInfo info) {
        if (action == GLFW.GLFW_PRESS) KxhClient.onModuleKey(window, input.key());
    }
}
