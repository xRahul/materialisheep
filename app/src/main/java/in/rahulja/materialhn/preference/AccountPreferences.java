package in.rahulja.materialhn.preference;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Locale;
import in.rahulja.materialhn.R;

/** Username and comment draft preferences. */
public final class AccountPreferences {

    private static final String DRAFT_PREFIX = "draft_%1$s";
    private static final String PREFERENCES_DRAFT = "_drafts";

    private AccountPreferences() {
    }

    public static String getUsername(Context context) {
        return PreferenceStore.getString(context, R.string.pref_username, (String) null);
    }

    public static void setUsername(Context context, String username) {
        PreferenceStore.setString(context, R.string.pref_username, username);
    }

    private static SharedPreferences draftsPreferences(Context context) {
        return context.getSharedPreferences(
                context.getPackageName() + PREFERENCES_DRAFT, Context.MODE_PRIVATE);
    }

    public static void saveDraft(Context context, String parentId, String draft) {
        draftsPreferences(context)
                .edit()
                .putString(String.format(Locale.US, DRAFT_PREFIX, parentId), draft)
                .apply();
    }

    public static String getDraft(Context context, String parentId) {
        return draftsPreferences(context)
                .getString(String.format(Locale.US, DRAFT_PREFIX, parentId), null);
    }

    public static void deleteDraft(Context context, String parentId) {
        draftsPreferences(context)
                .edit()
                .remove(String.format(Locale.US, DRAFT_PREFIX, parentId))
                .apply();
    }

    public static void clearDrafts(Context context) {
        draftsPreferences(context).edit().clear().apply();
    }
}
