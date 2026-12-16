package in.rahulja.materialhn.preference;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.StringRes;
import androidx.preference.PreferenceManager;

/**
 * Shared access to the default preferences file. All keys and file names stay
 * identical to the historical {@code Preferences} implementation.
 */
public final class PreferenceStore {

    private PreferenceStore() {
    }

    public static SharedPreferences defaultPreferences(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context);
    }

    public static boolean getBoolean(Context context, @StringRes int key, boolean defaultValue) {
        return defaultPreferences(context).getBoolean(context.getString(key), defaultValue);
    }

    public static int getInt(Context context, @StringRes int key, int defaultValue) {
        return defaultPreferences(context).getInt(context.getString(key), defaultValue);
    }

    public static float getFloatFromString(Context context, @StringRes int key, float defaultValue) {
        String value = getString(context, key, null);
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException | NullPointerException e) {
            return defaultValue;
        }
    }

    public static String getString(Context context, @StringRes int key, String defaultValue) {
        return defaultPreferences(context).getString(context.getString(key), defaultValue);
    }

    public static String getString(Context context, @StringRes int key, @StringRes int defaultValue) {
        return defaultPreferences(context)
                .getString(context.getString(key), context.getString(defaultValue));
    }

    public static String getString(Context context, String key, String defaultValue) {
        return defaultPreferences(context).getString(key, defaultValue);
    }

    public static void setBoolean(Context context, @StringRes int key, boolean value) {
        defaultPreferences(context).edit().putBoolean(context.getString(key), value).apply();
    }

    public static void setInt(Context context, @StringRes int key, int value) {
        defaultPreferences(context).edit().putInt(context.getString(key), value).apply();
    }

    public static void setString(Context context, @StringRes int key, String value) {
        setString(context, context.getString(key), value);
    }

    public static void setString(Context context, String key, String value) {
        defaultPreferences(context).edit().putString(key, value).apply();
    }

    public static void registerListener(
            Context context, SharedPreferences.OnSharedPreferenceChangeListener listener) {
        defaultPreferences(context).registerOnSharedPreferenceChangeListener(listener);
    }

    public static void unregisterListener(
            Context context, SharedPreferences.OnSharedPreferenceChangeListener listener) {
        defaultPreferences(context).unregisterOnSharedPreferenceChangeListener(listener);
    }

    public static void clear(Context context) {
        defaultPreferences(context).edit().clear().apply();
    }
}
