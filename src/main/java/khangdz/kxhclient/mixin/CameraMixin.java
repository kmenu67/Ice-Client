package khangdz.kxhclient.mixin;

import khangdz.kxhclient.module.visual.FreeCam;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean thirdPerson;

    @Shadow protected abstract void setPos(Vec3d pos);

    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void kxhclient$freeCam(World area, Entity focused, boolean third, boolean inverse, float tickProgress,
                                   CallbackInfo info) {
        FreeCam camera = FreeCam.active();
        if (camera == null) return;
        setRotation(camera.yaw(), camera.pitch());
        setPos(camera.position(tickProgress));
        thirdPerson = true; // draw the player's own model
    }
}
