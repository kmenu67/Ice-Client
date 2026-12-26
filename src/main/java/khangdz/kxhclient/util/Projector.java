package khangdz.kxhclient.util;

import khangdz.kxhclient.mixin.GameRendererAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Projects world-space lines onto the HUD. Buffers are reused between frames. */
public final class Projector {
    private static final float NEAR = 0.05f;
    private final Quaternionf inverse = new Quaternionf();
    private final Vector3f a = new Vector3f();
    private final Vector3f b = new Vector3f();
    private final Vector3f[] corners = new Vector3f[8];
    private Vec3d camera;
    private float focal;
    private int width;
    private int height;

    public Projector() {
        for (int i = 0; i < corners.length; i++) corners[i] = new Vector3f();
    }

    public boolean prepare(MinecraftClient client, DrawContext context, float tickDelta) {
        Camera cam = client.gameRenderer.getCamera();
        if (cam == null || !cam.isReady()) return false;
        camera = cam.getCameraPos();
        cam.getRotation().conjugate(inverse);
        width = context.getScaledWindowWidth();
        height = context.getScaledWindowHeight();
        float fov = ((GameRendererAccessor) client.gameRenderer).kxhclient$getFov(cam, tickDelta, true);
        focal = (float) (height / 2.0 / Math.tan(Math.toRadians(fov) / 2.0));
        return true;
    }

    /** Distance in GUI pixels from the eye to the projection plane. */
    public float focal() { return focal; }

    private float screenX, screenY;

    /** Computes the screen position of a world point; false if it is behind the camera. */
    public boolean project(double x, double y, double z) {
        toView(x, y, z, a);
        if (a.z > -NEAR) return false;
        screenX = width / 2f + a.x * focal / -a.z;
        screenY = height / 2f - a.y * focal / -a.z;
        return true;
    }

    public float screenX() { return screenX; }
    public float screenY() { return screenY; }

    private void toView(double x, double y, double z, Vector3f out) {
        out.set((float) (x - camera.x), (float) (y - camera.y), (float) (z - camera.z)).rotate(inverse);
    }

    public void box(DrawContext context, double x1, double y1, double z1, double x2, double y2, double z2, int color) {
        // Skip boxes whose bounding sphere is outside the view.
        toView((x1 + x2) / 2, (y1 + y2) / 2, (z1 + z2) / 2, a);
        float radius = (float) Math.sqrt((x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1) + (z2 - z1) * (z2 - z1)) / 2;
        float depth = -a.z;
        if (depth < -radius || Math.abs(a.x) > depth * width / (2 * focal) + radius * 2
                || Math.abs(a.y) > depth * height / (2 * focal) + radius * 2) return;
        // Bit 0 selects x, bit 1 selects y, bit 2 selects z.
        for (int i = 0; i < 8; i++) {
            toView((i & 1) == 0 ? x1 : x2, (i & 2) == 0 ? y1 : y2, (i & 4) == 0 ? z1 : z2, corners[i]);
        }
        for (int i = 0; i < 8; i++) {
            for (int bit = 1; bit <= 4; bit <<= 1) {
                if ((i & bit) == 0) segment(context, corners[i], corners[i | bit], color);
            }
        }
    }

    /** Factor that keeps an object of the given world size at least minPixels tall on screen. */
    public double growth(double x, double y, double z, double worldSize, double minPixels) {
        toView(x, y, z, a);
        return Math.max(1.0, minPixels * -a.z / (focal * worldSize));
    }

    /** Line from the crosshair to a world point, including points behind the camera. */
    public void tracer(DrawContext context, double x, double y, double z, int color) {
        toView(x, y, z, b);
        float cx = width / 2f, cy = height / 2f;
        if (b.z < -NEAR) {
            line(context, cx, cy, cx + b.x * focal / -b.z, cy - b.y * focal / -b.z, color);
            return;
        }
        float dx = b.x, dy = -b.y;
        float length = (float) Math.hypot(dx, dy);
        if (length < 1.0e-4f) {
            dx = 0;
            dy = 1;
            length = 1;
        }
        float reach = width + height;
        line(context, cx, cy, cx + dx / length * reach, cy + dy / length * reach, color);
    }

    private void segment(DrawContext context, Vector3f from, Vector3f to, int color) {
        a.set(from);
        b.set(to);
        if (a.z > -NEAR && b.z > -NEAR) return;
        if (a.z > -NEAR) a.lerp(b, (-NEAR - a.z) / (b.z - a.z));
        else if (b.z > -NEAR) b.lerp(a, (-NEAR - b.z) / (a.z - b.z));
        float cx = width / 2f, cy = height / 2f;
        line(context, cx + a.x * focal / -a.z, cy - a.y * focal / -a.z,
                cx + b.x * focal / -b.z, cy - b.y * focal / -b.z, color);
    }

    /** Clips to the screen (Liang-Barsky), then draws a rotated 1px quad. */
    public void line(DrawContext context, float x1, float y1, float x2, float y2, int color) {
        float dx = x2 - x1, dy = y2 - y1;
        float t0 = 0, t1 = 1;
        for (int edge = 0; edge < 4; edge++) {
            float p = edge == 0 ? -dx : edge == 1 ? dx : edge == 2 ? -dy : dy;
            float q = edge == 0 ? x1 : edge == 1 ? width - x1 : edge == 2 ? y1 : height - y1;
            if (p == 0) {
                if (q < 0) return;
                continue;
            }
            float t = q / p;
            if (p < 0) t0 = Math.max(t0, t);
            else t1 = Math.min(t1, t);
            if (t0 > t1) return;
        }
        float length = (float) Math.hypot(dx, dy) * (t1 - t0);
        if (!(length >= 0.5f)) return;
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x1 + dx * t0, y1 + dy * t0);
        matrices.rotate((float) Math.atan2(dy, dx));
        context.fill(0, 0, Math.max(1, Math.round(length)), 1, color);
        matrices.popMatrix();
    }
}
