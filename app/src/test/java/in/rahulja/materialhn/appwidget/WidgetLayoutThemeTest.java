package in.rahulja.materialhn.appwidget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.XmlResourceParser;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.xmlpull.v1.XmlPullParser;

import java.io.IOException;

import in.rahulja.materialhn.R;

/**
 * Remote views are inflated by the launcher process, so widget layouts must use a framework
 * theme instead of the AppCompat theme the app itself uses; an AppCompat theme there is what
 * broke widget inflation before upstream commit 3ba2700b.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {31, 34})
public class WidgetLayoutThemeTest {

    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";

    @Test
    public void widgetLayoutsUseFrameworkTheme() throws IOException, org.xmlpull.v1.XmlPullParserException {
        Context context = ApplicationProvider.getApplicationContext();
        int[] layouts = {
            R.layout.appwidget,
            R.layout.appwidget_dark,
            R.layout.appwidget_light,
            R.layout.item_widget,
            R.layout.item_widget_light
        };
        for (int layout : layouts) {
            String name = context.getResources().getResourceEntryName(layout);
            int theme;
            try (XmlResourceParser parser = context.getResources().getXml(layout)) {
                int event = parser.getEventType();
                while (event != XmlPullParser.START_TAG && event != XmlPullParser.END_DOCUMENT) {
                    event = parser.next();
                }
                theme = parser.getAttributeResourceValue(ANDROID_NS, "theme", 0);
            }
            assertTrue("Missing android:theme in " + name, theme != 0);
            assertEquals(
                "Widget layout " + name + " must use a framework theme",
                "android",
                context.getResources().getResourcePackageName(theme));
        }
    }
}
