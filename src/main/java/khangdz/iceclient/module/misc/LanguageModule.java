package khangdz.iceclient.module.misc;

import khangdz.iceclient.module.Category;
import khangdz.iceclient.module.Module;
import khangdz.iceclient.setting.ChoiceSetting;
import khangdz.iceclient.util.Lang;

/** Not an on/off module: tapping it opens the language list. */
public final class LanguageModule extends Module {
    public LanguageModule() {
        super("language", "Language", "Choose the menu language", Category.MISC);
        add(new ChoiceSetting("language", "Language", Lang.NAMES, Lang::language, Lang::select));
    }

    @Override public boolean toggleable() { return false; }
    @Override public boolean persistsEnabled() { return false; }
}
