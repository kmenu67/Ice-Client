package khangdz.kxhclient.gui.components;

/** Colors and layout of the ClickGUI, chosen in the HUD Editor. */
public final class Theme {
    private record Preset(String name, int accent, int accentDark, int background, int panel, int row) { }

    private static final Preset[] PRESETS = {
            new Preset("Dark Red", 0xFFB3121F, 0xFF6E0B14, 0xF20E0E10, 0xFF19191D, 0xFF232329),
            new Preset("Black", 0xFF5A5A62, 0xFF303036, 0xF8000000, 0xFF0C0C0E, 0xFF17171A),
            new Preset("Dark Gray", 0xFF80808A, 0xFF4A4A52, 0xF2202024, 0xFF2A2A30, 0xFF36363D),
            new Preset("Blue", 0xFF1F6FD0, 0xFF123F78, 0xF20B1018, 0xFF121A26, 0xFF1C2838),
            new Preset("Purple", 0xFF8A3FD0, 0xFF4E2078, 0xF2100B18, 0xFF1A1226, 0xFF281C38),
            new Preset("Ice", 0xFF1798B8, 0xFF0D566B, 0xF20A1216, 0xFF112027, 0xFF1B2F38),
            new Preset("Green", 0xFF1E9A50, 0xFF10572D, 0xF20A140E, 0xFF112018, 0xFF1B3024),
    };

    public static final int WHITE = 0xFFFFFFFF;
    public static final int MUTED = 0xFF9A9AA2;
    public static int ACCENT, ACCENT_DARK, BACKGROUND, PANEL, ROW;
    private static int index;
    private static boolean vertical;

    static {
        select(0);
    }

    private Theme() { }

    public static int count() { return PRESETS.length; }
    public static String name(int i) { return PRESETS[i].name(); }
    public static int accent(int i) { return PRESETS[i].accent(); }
    public static int index() { return index; }
    public static boolean vertical() { return vertical; }
    public static void setVertical(boolean value) { vertical = value; }

    public static void select(int i) {
        index = i >= 0 && i < PRESETS.length ? i : 0;
        Preset p = PRESETS[index];
        ACCENT = p.accent();
        ACCENT_DARK = p.accentDark();
        BACKGROUND = p.background();
        PANEL = p.panel();
        ROW = p.row();
    }

    public static void select(String name) {
        for (int i = 0; i < PRESETS.length; i++) {
            if (PRESETS[i].name().equals(name)) select(i);
        }
    }
}
