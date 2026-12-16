package in.rahulja.materialhn.preference;

import android.content.Context;
import android.text.TextUtils;
import androidx.annotation.NonNull;
import in.rahulja.materialhn.R;
import in.rahulja.materialhn.data.AlgoliaPopularClient;

/** Navigation, link handling, launch screen and feed range preferences. */
public final class InteractionPreferences {

    private InteractionPreferences() {
    }

    public static boolean externalBrowserEnabled(Context context) {
        return PreferenceStore.getBoolean(context, R.string.pref_external, false);
    }

    public static boolean navigationEnabled(Context context) {
        return PreferenceStore.getBoolean(context, R.string.pref_navigation, false);
    }

    public static boolean navigationVibrationEnabled(Context context) {
        return PreferenceStore.getBoolean(context, R.string.pref_navigation_vibrate, true);
    }

    public static boolean customTabsEnabled(Context context) {
        return PreferenceStore.getBoolean(context, R.string.pref_custom_tab, true);
    }

    public static void setPopularRange(
            Context context, @AlgoliaPopularClient.Range @NonNull String range) {
        PreferenceStore.setString(context, R.string.pref_popular_range, range);
    }

    @NonNull
    public static String getPopularRange(Context context) {
        return PreferenceStore.getString(
                context, R.string.pref_popular_range, AlgoliaPopularClient.LAST_24H);
    }

    @NonNull
    public static String getLaunchScreen(Context context) {
        return PreferenceStore.getString(
                context, R.string.pref_launch_screen, R.string.pref_launch_screen_value_top);
    }

    public static boolean isLaunchScreenLast(Context context) {
        return TextUtils.equals(
                context.getString(R.string.pref_launch_screen_value_last),
                getLaunchScreen(context));
    }
}
