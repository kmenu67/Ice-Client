package khangdz.kxhclient.gui.components;

import khangdz.kxhclient.util.Lang;
import khangdz.kxhclient.setting.ActionSetting;
import khangdz.kxhclient.setting.BoolSetting;
import khangdz.kxhclient.setting.ChoiceSetting;
import khangdz.kxhclient.setting.ColorSetting;
import khangdz.kxhclient.setting.CycleSetting;
import khangdz.kxhclient.setting.KeySetting;
import khangdz.kxhclient.setting.NumberSetting;
import khangdz.kxhclient.setting.Setting;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

/** Scrollable settings list with mouse and touch input. */
public final class SettingsPanel {
    private static final int[] SWATCHES = {0xFFFFFF, 0xFF3030, 0xB3121F, 0xFFA000, 0xFFE040, 0x30FF60, 0x40F0FF, 0xB040FF};

    private abstract static class Row {
        final int height;
        Row(int height) { this.height = height; }
        abstract void render(DrawContext c, TextRenderer font, int x, int y, int w);
        void tap(double localX, int w) { }
    }

    private static final class Slider extends Row {
        final String label;
        final double min, step;
        final DoubleSupplier max, get;
        final DoubleConsumer set;
        String typed;

        Slider(String label, double min, DoubleSupplier max, double step, DoubleSupplier get, DoubleConsumer set) {
            super(28);
            this.label = label;
            this.min = min;
            this.max = max;
            this.step = step;
            this.get = get;
            this.set = set;
        }

        @Override void render(DrawContext c, TextRenderer font, int x, int y, int w) {
            String value = typed != null ? typed + "_" : step >= 1
                    ? Integer.toString((int) Math.round(get.getAsDouble()))
                    : Double.toString(Math.round(get.getAsDouble() * 10) / 10.0);
            c.drawText(font, font.trimToWidth(translated(), w - 46), x + 4, y + 4, Theme.WHITE, false);
            c.fill(x + w - 40, y + 2, x + w - 2, y + 14, typed != null ? Theme.ACCENT_DARK : Theme.ROW);
            c.drawText(font, value, x + w - 37, y + 4, Theme.WHITE, false);
            double range = max.getAsDouble() - min;
            int filled = range <= 0 ? 0 : (int) ((w - 8) * MathHelper.clamp((get.getAsDouble() - min) / range, 0, 1));
            c.fill(x + 4, y + 20, x + w - 4, y + 23, Theme.ROW);
            c.fill(x + 4, y + 20, x + 4 + filled, y + 23, Theme.ACCENT);
            c.fill(x + 2 + filled, y + 17, x + 6 + filled, y + 26, Theme.WHITE);
        }

        /** Color channel labels are two words, translated separately. */
        private String translated() {
            for (String channel : new String[] {" Red", " Green", " Blue"}) {
                if (label.endsWith(channel)) {
                    return Lang.t(label.substring(0, label.length() - channel.length())) + " "
                            + Lang.t(channel.substring(1));
                }
            }
            return Lang.t(label);
        }

        void slide(double localX, int w) {
            double t = MathHelper.clamp((localX - 4) / (w - 8), 0, 1);
            set.accept(min + t * (max.getAsDouble() - min));
        }
    }

    private final TextRenderer font;
    private final Runnable onChange;
    private final List<Row> rows = new ArrayList<>();
    private int x, y, width, height;
    private double scroll;
    private double pressX, pressY;
    private boolean pressed, scrolling;
    private Slider dragging;
    private Slider editing;
    private KeySetting listening;

    public SettingsPanel(TextRenderer font, List<Setting> settings, Runnable onChange) {
        this.font = font;
        this.onChange = onChange;
        for (Setting s : settings) addRows(s);
    }

    private void addRows(Setting setting) {
        if (setting instanceof CycleSetting cycle) {
            rows.add(new Row(18) {
                @Override void render(DrawContext c, TextRenderer f, int x, int y, int w) {
                    String value = Lang.t(cycle.value());
                    int box = f.getWidth(value) + 8;
                    c.drawText(f, f.trimToWidth(Lang.t(cycle.name), w - box - 8), x + 4, y + 5, Theme.WHITE, false);
                    c.fill(x + w - box - 2, y + 2, x + w - 2, y + 16, Theme.ACCENT_DARK);
                    c.drawText(f, value, x + w - box + 2, y + 5, Theme.WHITE, false);
                }
                @Override void tap(double localX, int w) { cycle.next(); }
            });
        } else if (setting instanceof ChoiceSetting choice) {
            for (int i = 0; i < choice.options.length; i++) {
                int option = i;
                rows.add(new Row(18) {
                    @Override void render(DrawContext c, TextRenderer f, int x, int y, int w) {
                        c.fill(x + 2, y + 1, x + w - 2, y + 16,
                                choice.get() == option ? Theme.ACCENT : Theme.ROW);
                        c.drawText(f, choice.options[option], x + 8, y + 5, Theme.WHITE, false);
                    }
                    @Override void tap(double localX, int w) { choice.set(option); }
                });
            }
        } else if (setting instanceof KeySetting key) {
            rows.add(new Row(18) {
                @Override void render(DrawContext c, TextRenderer f, int x, int y, int w) {
                    String value = listening == key ? Lang.t("Press...") : Lang.t(key.label());
                    int box = Math.max(24, f.getWidth(value) + 8);
                    c.drawText(f, Lang.t(key.name), x + 4, y + 5, Theme.WHITE, false);
                    c.fill(x + w - box - 2, y + 2, x + w - 2, y + 16, listening == key ? Theme.ACCENT : Theme.ROW);
                    c.drawText(f, value, x + w - box + 2, y + 5, Theme.WHITE, false);
                }
                @Override void tap(double localX, int w) { listening = key; }
            });
        } else if (setting instanceof BoolSetting bool) {
            rows.add(new Row(18) {
                @Override void render(DrawContext c, TextRenderer f, int x, int y, int w) {
                    c.drawText(f, f.trimToWidth(Lang.t(bool.name), w - 30), x + 4, y + 5, Theme.WHITE, false);
                    c.fill(x + w - 24, y + 3, x + w - 2, y + 15, bool.get() ? Theme.ACCENT : Theme.ROW);
                    int knob = bool.get() ? x + w - 13 : x + w - 23;
                    c.fill(knob, y + 4, knob + 10, y + 14, Theme.WHITE);
                }
                @Override void tap(double localX, int w) { bool.set(!bool.get()); }
            });
        } else if (setting instanceof ActionSetting action) {
            rows.add(new Row(18) {
                @Override void render(DrawContext c, TextRenderer f, int x, int y, int w) {
                    c.fill(x + 2, y + 1, x + w - 2, y + 16, Theme.ACCENT_DARK);
                    c.drawText(f, Lang.t(action.name), x + (w - f.getWidth(Lang.t(action.name))) / 2, y + 5, Theme.WHITE, false);
                }
                @Override void tap(double localX, int w) { action.run(); }
            });
        } else if (setting instanceof NumberSetting n) {
            rows.add(new Slider(n.name, n.min, n::max, n.step, n::get, n::set));
        } else if (setting instanceof ColorSetting color) {
            rows.add(new Row(18) {
                @Override void render(DrawContext c, TextRenderer f, int x, int y, int w) {
                    int cell = (w - 4) / SWATCHES.length;
                    for (int i = 0; i < SWATCHES.length; i++) {
                        int left = x + 2 + i * cell;
                        if (color.get() == SWATCHES[i]) c.fill(left, y + 1, left + cell, y + 17, Theme.WHITE);
                        c.fill(left + 1, y + 2, left + cell - 1, y + 16, 0xFF000000 | SWATCHES[i]);
                    }
                }
                @Override void tap(double localX, int w) {
                    int i = (int) ((localX - 2) / ((w - 4) / SWATCHES.length));
                    if (i >= 0 && i < SWATCHES.length) color.set(SWATCHES[i]);
                }
            });
            String[] channels = {"Red", "Green", "Blue"};
            for (int i = 0; i < 3; i++) {
                int shift = 16 - i * 8;
                rows.add(new Slider(color.name + " " + channels[i], 0, () -> 255, 1,
                        () -> (color.get() >> shift) & 255,
                        v -> color.set((color.get() & ~(255 << shift)) | ((int) Math.round(v) << shift))));
            }
        }
    }

    public void setBounds(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        clampScroll();
    }

    private void clampScroll() {
        int total = 0;
        for (Row row : rows) total += row.height;
        scroll = MathHelper.clamp(scroll, 0, Math.max(0, total - height));
    }

    public void render(DrawContext context) {
        context.enableScissor(x, y, x + width, y + height);
        int rowY = y - (int) scroll;
        for (Row row : rows) {
            if (rowY + row.height > y && rowY < y + height) row.render(context, font, x, rowY, width);
            rowY += row.height;
        }
        context.disableScissor();
    }

    private Row rowAt(double mouseY) {
        double rowY = y - scroll;
        for (Row row : rows) {
            if (mouseY >= rowY && mouseY < rowY + row.height) return row;
            rowY += row.height;
        }
        return null;
    }

    private int localY(Row target, double mouseY) {
        double rowY = y - scroll;
        for (Row row : rows) {
            if (row == target) break;
            rowY += row.height;
        }
        return (int) (mouseY - rowY);
    }

    public boolean press(double mx, double my) {
        commit();
        if (mx < x || mx >= x + width || my < y || my >= y + height) return false;
        pressed = true;
        scrolling = false;
        pressX = mx;
        pressY = my;
        // Only the slider track starts a slide, so the rest of the row can be swiped to scroll.
        if (rowAt(my) instanceof Slider slider && localY(slider, my) >= 14) {
            dragging = slider;
            slider.slide(mx - x, width);
            onChange.run();
        }
        return true;
    }

    public void drag(double mx, double my, double deltaY) {
        if (dragging != null) {
            dragging.slide(mx - x, width);
            onChange.run();
        } else if (pressed && (scrolling || Math.abs(my - pressY) > 4)) {
            scrolling = true;
            scroll -= deltaY;
            clampScroll();
        }
    }

    public void release(double mx, double my) {
        if (pressed && dragging == null && !scrolling && Math.abs(mx - pressX) <= 4) {
            Row row = rowAt(pressY);
            if (row instanceof Slider slider) {
                if (mx >= x + width - 40) {
                    editing = slider;
                    slider.typed = "";
                }
            } else if (row != null) {
                row.tap(pressX - x, width);
                onChange.run();
            }
        }
        pressed = false;
        dragging = null;
    }

    public void scroll(double amount) {
        scroll -= amount * 18;
        clampScroll();
    }

    public boolean isEditing() { return editing != null || listening != null; }

    private void bind(int key) {
        listening.set(key);
        listening = null;
        onChange.run();
    }

    public void type(String text) {
        if (listening != null && text.length() == 1 && Character.isLetterOrDigit(text.charAt(0))
                && text.charAt(0) < 128) {
            bind(Character.toUpperCase(text.charAt(0))); // GLFW codes for A-Z and 0-9 match ASCII
            return;
        }
        if (editing == null) return;
        for (int i = 0; i < text.length() && editing.typed.length() < 6; i++) {
            char ch = text.charAt(i);
            if (ch >= '0' && ch <= '9' || ch == '.') editing.typed += ch;
        }
    }

    public void editKey(int key) {
        if (listening != null) {
            boolean clear = key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_DELETE
                    || key == GLFW.GLFW_KEY_BACKSPACE;
            bind(clear ? KeySetting.NONE : key);
            return;
        }
        if (editing == null) return;
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            commit();
        } else if (key == GLFW.GLFW_KEY_ESCAPE) {
            editing.typed = null;
            editing = null;
        } else if (key == GLFW.GLFW_KEY_BACKSPACE && !editing.typed.isEmpty()) {
            editing.typed = editing.typed.substring(0, editing.typed.length() - 1);
        }
    }

    public void commit() {
        listening = null;
        if (editing == null) return;
        try {
            editing.set.accept(Double.parseDouble(editing.typed));
            onChange.run();
        } catch (NumberFormatException ignored) {
            // Empty or partial input keeps the old value.
        }
        editing.typed = null;
        editing = null;
    }
}
