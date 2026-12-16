package in.rahulja.materialhn.widget;

import android.view.MenuItem;
import in.rahulja.materialhn.R;

/** Handles the article menu items owned by the web fragment. */
public final class WebMenuActions {

    public interface Host {
        void showFontPreferences();

        void toggleReadability();
    }

    private final Host mHost;

    public WebMenuActions(Host host) {
        mHost = host;
    }

    public boolean handle(MenuItem item) {
        if (item.getItemId() == R.id.menu_font_options) {
            mHost.showFontPreferences();
            return true;
        }
        if (item.getItemId() == R.id.menu_readability) {
            mHost.toggleReadability();
            return true;
        }
        return false;
    }
}
