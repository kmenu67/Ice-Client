package khangdz.iceclient.module.visual;

import khangdz.iceclient.module.Category;
import khangdz.iceclient.module.Module;
import khangdz.iceclient.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Moves only the camera. The player receives no movement input and keeps its position and rotation. */
public final class FreeCam extends Module {
    private static FreeCam instance;
    private final NumberSetting speed = add(new NumberSetting("speed", "Speed", 1.0, 0.1, 4.0, 0.1));
    private ClientPlayerEntity owner;
    private Input savedInput;
    private boolean savedCulling;
    private Vec3d position = Vec3d.ZERO;
    private Vec3d previous = Vec3d.ZERO;
    private float yaw;
    private float pitch;

    public FreeCam() {
        super("free_cam", "Free Cam", "Fly the camera while your player stays put", Category.VISUAL);
        instance = this;
    }

    /** The running instance, or null when the camera is the normal one. */
    public static FreeCam active() {
        return instance != null && instance.owner != null ? instance : null;
    }

    @Override public boolean persistsEnabled() { return false; }
    @Override protected void onEnable() { start(MinecraftClient.getInstance()); }
    @Override protected void onDisable() { stop(); }
    @Override public void onWorldChange() { setEnabled(false); }

    private void start(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || owner != null) return;
        owner = player;
        position = previous = player.getEyePos();
        yaw = player.getYaw();
        pitch = player.getPitch();
        savedInput = player.input;
        player.input = new Input();
        player.setSprinting(false);
        savedCulling = client.chunkCullingEnabled;
        client.chunkCullingEnabled = false; // the camera may be inside terrain
    }

    private void stop() {
        if (owner == null) return;
        owner.input = savedInput;
        MinecraftClient.getInstance().chunkCullingEnabled = savedCulling;
        owner = null;
        savedInput = null;
    }

    @Override
    public void tick(MinecraftClient client) {
        if (client.player != owner || !client.player.isAlive()) { // died or respawned
            setEnabled(false);
            return;
        }
        previous = position;
        if (client.currentScreen != null) return;
        var options = client.options;
        double forward = axis(options.forwardKey.isPressed(), options.backKey.isPressed());
        double right = axis(options.rightKey.isPressed(), options.leftKey.isPressed());
        double up = axis(options.jumpKey.isPressed(), options.sneakKey.isPressed());
        double step = speed.get() * (options.sprintKey.isPressed() ? 1.0 : 0.5);
        double angle = Math.toRadians(yaw);
        double sin = Math.sin(angle), cos = Math.cos(angle);
        position = position.add((-sin * forward - cos * right) * step, up * step, (cos * forward - sin * right) * step);
    }

    private static double axis(boolean positive, boolean negative) {
        return (positive ? 1 : 0) - (negative ? 1 : 0);
    }

    public void look(double deltaX, double deltaY) {
        yaw += (float) deltaX * 0.15f;
        pitch = MathHelper.clamp(pitch + (float) deltaY * 0.15f, -90, 90);
    }

    public Vec3d position(float tickProgress) { return previous.lerp(position, tickProgress); }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
}
