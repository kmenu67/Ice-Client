package khangdz.kxhclient.gui;

import khangdz.kxhclient.util.Lang;
import khangdz.kxhclient.config.ConfigManager;
import khangdz.kxhclient.gui.components.SettingsPanel;
import khangdz.kxhclient.gui.components.Theme;
import khangdz.kxhclient.module.Category;
import khangdz.kxhclient.module.Module;
import khangdz.kxhclient.module.ModuleManager;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ClickGuiScreen extends Screen {
    private static final int HEADER = 24;
    private static final int SIDEBAR = 62;
    private static final long LONG_PRESS_MS = 450;

    private final ModuleManager modules;
    private final ConfigManager config;
    private final List<Module> shown = new ArrayList<>();
    private final Map<Module, Float> toggleAnimation = new HashMap<>();
    private final String version = FabricLoader.getInstance().getModContainer("kxhclient")
            .map(c -> "v" + c.getMetadata().getVersion().getFriendlyString()).orElse("");
    private final long openedAt = System.currentTimeMillis();
    private Category category = Category.PLAYER;
    private String search = "";
    private boolean searching;
    private Module selected;
    private SettingsPanel settings;
    private int left, top, panelWidth, panelHeight;
    private double scroll;
    private Module pressedModule;
    private double pressX, pressY;
    private long pressTime;
    private boolean scrolling;

    public ClickGuiScreen(ModuleManager modules, ConfigManager config) {
        super(Text.literal("KXH Client"));
        this.modules = modules;
        this.config = config;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(width - 12, Theme.vertical() ? 260 : 460);
        panelHeight = Math.min(height - 8, Theme.vertical() ? 420 : 280);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        filter();
    }

    private void filter() {
        shown.clear();
        String query = search.toLowerCase(Locale.ROOT);
        for (Module m : modules.all()) {
            boolean match = query.isEmpty() ? m.category == category : m.name.toLowerCase(Locale.ROOT).contains(query)
                    || Lang.t(m.name).toLowerCase(Locale.ROOT).contains(query);
            if (match) shown.add(m);
        }
        clampScroll();
    }

    private void clampScroll() {
        scroll = MathHelper.clamp(scroll, 0, Math.max(0, shown.size() * rowHeight() - listHeight()));
    }

    private int rowHeight() { return Theme.vertical() ? 18 : 26; }
    private int bodyHeight() { return panelHeight - HEADER; }
    private int contentWidth() { return panelWidth - SIDEBAR; }
    private int listLeft() { return left + SIDEBAR; }
    private int listTop() { return top + HEADER; }

    // Horizontal puts settings beside the list, vertical puts them below it.
    private int listWidth() {
        return selected == null || Theme.vertical() ? contentWidth() : contentWidth() / 2;
    }

    private int listHeight() {
        return selected == null || !Theme.vertical() ? bodyHeight() : Math.max(54, bodyHeight() * 2 / 5);
    }

    private int settingsLeft() { return Theme.vertical() ? listLeft() : listLeft() + listWidth(); }
    private int settingsTop() { return Theme.vertical() ? listTop() + listHeight() : listTop(); }
    private int settingsWidth() { return left + panelWidth - settingsLeft(); }
    private int settingsHeader() { return Theme.vertical() ? 16 : 30; }

    private boolean inSettings(double mx, double my) {
        return selected != null && mx >= settingsLeft() && mx < left + panelWidth
                && my >= settingsTop() && my < top + panelHeight;
    }

    private void select(Module module) {
        if (settings != null) settings.commit();
        selected = module;
        settings = module == null ? null : new SettingsPanel(textRenderer,
                module.toggleable() ? module.settings()
                        : module.settings().stream().filter(s -> s != module.key()).toList(), config::markDirty);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0x90000000); // no blur: cheaper on mobile GPUs
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (pressedModule != null && !scrolling && System.currentTimeMillis() - pressTime >= LONG_PRESS_MS) {
            select(pressedModule);
            pressedModule = null;
        }
        float open = Math.min(1f, (System.currentTimeMillis() - openedAt) / 150f);
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(0, (1 - open) * (1 - open) * 14);

        context.fill(left, top, left + panelWidth, top + panelHeight, Theme.BACKGROUND);
        context.fill(left, top, left + panelWidth, top + HEADER, Theme.PANEL);
        context.fill(left, top + HEADER - 1, left + panelWidth, top + HEADER, Theme.ACCENT);
        context.drawText(textRenderer, "KXH Client", left + 6, top + 8, Theme.WHITE, true);

        int searchLeft = left + 72, searchRight = left + panelWidth - 92;
        context.fill(searchLeft, top + 4, searchRight, top + 19, searching ? Theme.ACCENT_DARK : Theme.ROW);
        String label = search.isEmpty() && !searching ? Lang.t("Search...") : search + (searching ? "_" : "");
        context.drawText(textRenderer, textRenderer.trimToWidth(label, searchRight - searchLeft - 8),
                searchLeft + 4, top + 8, search.isEmpty() ? Theme.MUTED : Theme.WHITE, false);
        context.fill(left + panelWidth - 88, top + 4, left + panelWidth - 24, top + 19, Theme.ACCENT_DARK);
        context.drawText(textRenderer, Lang.t("HUD Editor"), left + panelWidth - 84, top + 8, Theme.WHITE, false);
        context.drawText(textRenderer, "X", left + panelWidth - 14, top + 8, Theme.WHITE, false);

        int y = top + HEADER + 4;
        for (Category c : Category.values()) {
            boolean active = c == category && search.isEmpty();
            context.fill(left + 3, y, left + SIDEBAR - 3, y + 20, active ? Theme.ACCENT : Theme.ROW);
            context.drawText(textRenderer, Lang.t(c.title), left + 8, y + 6, Theme.WHITE, false);
            y += 23;
        }

        context.drawText(textRenderer, version, left + 6, top + panelHeight - 11, Theme.MUTED, false);
        renderList(context);
        if (selected != null) {
            int sx = settingsLeft(), sy = settingsTop(), sw = settingsWidth();
            context.fill(sx, sy, sx + sw, top + panelHeight, Theme.PANEL);
            context.fill(sx, sy, sx + sw, sy + 1, Theme.ACCENT);
            context.drawText(textRenderer, textRenderer.trimToWidth(Lang.t(selected.name), sw - 24),
                    sx + 6, sy + 5, Theme.WHITE, true);
            context.drawText(textRenderer, "<", sx + sw - 12, sy + 5, Theme.MUTED, false);
            if (!Theme.vertical()) {
                context.drawText(textRenderer, textRenderer.trimToWidth(Lang.t(selected.description), sw - 10),
                        sx + 6, sy + 17, Theme.MUTED, false);
            }
            settings.setBounds(sx + 2, sy + settingsHeader(), sw - 4,
                    top + panelHeight - sy - settingsHeader() - 2);
            settings.render(context);
        }
        matrices.popMatrix();
    }

    private void renderList(DrawContext context) {
        int x = listLeft(), w = listWidth(), row = rowHeight();
        clampScroll();
        context.enableScissor(x, listTop(), x + w, listTop() + listHeight());
        int y = listTop() + 2 - (int) scroll;
        for (Module m : shown) {
            float anim = toggleAnimation.getOrDefault(m, m.isEnabled() ? 1f : 0f);
            anim += ((m.isEnabled() ? 1f : 0f) - anim) * 0.25f;
            toggleAnimation.put(m, anim);
            context.fill(x + 2, y, x + w - 2, y + row - 2, m == selected ? Theme.PANEL : Theme.ROW);
            context.fill(x + 2, y, x + 4 + (int) (anim * 3), y + row - 2, m.isEnabled() ? Theme.ACCENT : Theme.MUTED);
            String name = Lang.t(m.name);
            String title = m.key().get() > 0 ? name + " [" + m.key().label() + "]" : name;
            context.drawText(textRenderer, title, x + 12, y + (row - 10) / 2 - (Theme.vertical() ? 0 : 5),
                    m.isEnabled() || !m.toggleable() ? Theme.WHITE : Theme.MUTED, false);
            if (!Theme.vertical()) {
                context.drawText(textRenderer, textRenderer.trimToWidth(Lang.t(m.description), w - 36),
                        x + 12, y + 14, Theme.MUTED, false);
            }
            context.drawText(textRenderer, ">", x + w - 14, y + (row - 10) / 2, Theme.WHITE, false);
            y += row;
        }
        if (shown.isEmpty()) {
            context.drawText(textRenderer, Lang.t(search.isEmpty() ? "No modules yet" : "No matches"),
                    x + 8, listTop() + 8, Theme.MUTED, false);
        }
        context.disableScissor();
    }

    private Module moduleAt(double mx, double my) {
        if (mx < listLeft() || mx >= listLeft() + listWidth() || my < listTop() || my >= listTop() + listHeight()) {
            return null;
        }
        int index = (int) Math.floor((my - (listTop() + 2) + scroll) / rowHeight());
        return index >= 0 && index < shown.size() ? shown.get(index) : null;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        if (settings != null) settings.commit();
        searching = false;
        if (my >= top && my < top + HEADER) {
            if (mx >= left + panelWidth - 22) close();
            else if (mx >= left + panelWidth - 88) client.setScreen(new HudEditorScreen(this, config));
            else if (mx >= left + 72 && mx < left + panelWidth - 92) searching = true;
            return true;
        }
        if (mx >= left && mx < listLeft()) {
            int index = (int) Math.floor((my - (top + HEADER + 4)) / 23);
            if (index >= 0 && index < Category.values().length) {
                category = Category.values()[index];
                search = "";
                scroll = 0;
                select(null);
                filter();
            }
            return true;
        }
        if (inSettings(mx, my)) {
            if (my < settingsTop() + 16 && mx >= left + panelWidth - 20) select(null);
            else settings.press(mx, my);
            return true;
        }
        Module module = moduleAt(mx, my);
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            if (module != null) select(module);
            return true;
        }
        pressedModule = module;
        pressX = mx;
        pressY = my;
        pressTime = System.currentTimeMillis();
        scrolling = false;
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (settings != null) settings.drag(click.x(), click.y(), deltaY);
        if (pressedModule != null || scrolling) {
            if (scrolling || Math.abs(click.y() - pressY) > 4) {
                scrolling = true;
                pressedModule = null;
                scroll -= deltaY;
                clampScroll();
            }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (settings != null) settings.release(click.x(), click.y());
        // Toggle on release, so swiping the list never flips a module.
        Module module = pressedModule;
        pressedModule = null;
        scrolling = false;
        if (module != null && module == moduleAt(click.x(), click.y())) {
            if (!module.toggleable()
                    || click.x() >= listLeft() + listWidth() - 22 && Math.abs(click.x() - pressX) <= 4) {
                select(module);
            } else {
                module.setEnabled(!module.isEnabled());
                config.markDirty();
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (inSettings(mouseX, mouseY)) {
            settings.scroll(vertical);
        } else {
            scroll -= vertical * rowHeight();
            clampScroll();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (settings != null && settings.isEditing()) {
            settings.editKey(input.key());
            return true;
        }
        if (searching && input.key() == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            filter();
            return true;
        }
        return super.keyPressed(input); // ESC closes
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (settings != null && settings.isEditing()) {
            settings.type(input.asString());
        } else if (searching && search.length() < 24) {
            search += input.asString();
            scroll = 0;
            select(null);
            filter();
        }
        return true;
    }

    @Override
    public void removed() {
        if (settings != null) settings.commit();
        config.save();
    }

    @Override
    public boolean shouldPause() { return false; }
}
