/*
 * Copyright (c) 2015 Ha Duy Trung
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package in.rahulja.materialhn;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.text.TextUtils;
import android.util.Log;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.annotation.StyleRes;
import androidx.annotation.VisibleForTesting;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;
import in.rahulja.materialhn.annotation.PublicApi;
import in.rahulja.materialhn.annotation.Synthetic;
import in.rahulja.materialhn.data.AlgoliaPopularClient;
import in.rahulja.materialhn.preference.AccountPreferences;
import in.rahulja.materialhn.preference.DisplayPreferences;
import in.rahulja.materialhn.preference.InteractionPreferences;
import in.rahulja.materialhn.preference.PreferenceStore;
import in.rahulja.materialhn.preference.ThemePreference;

@SuppressWarnings("WeakerAccess")
@PublicApi
/**
 * A utility class for accessing and modifying application preferences.
 */
public class Preferences {
    @VisibleForTesting
    static volatile Boolean sReleaseNotesSeen = null;

    public enum SwipeAction {
        None,
        Vote,
        Save,
        Refresh,
        Share
    }

    public enum StoryViewMode {
        Comment,
        Article,
        Readability
    }

    private static final BoolToStringPref[] PREF_MIGRATION = new BoolToStringPref[] {
            new BoolToStringPref(R.string.pref_item_click, false,
                    R.string.pref_story_display, R.string.pref_story_display_value_comments),
            new BoolToStringPref(R.string.pref_item_search_recent, true,
                    R.string.pref_search_sort, R.string.pref_search_sort_value_default)
    };

    /**
     * Synchronizes the summary of all preferences.
     *
     * @param preferenceManager The preference manager.
     */
    public static void sync(PreferenceManager preferenceManager) {
        Map<String, ?> map = preferenceManager.getSharedPreferences().getAll();
        for (String key : map.keySet()) {
            sync(preferenceManager, key);
        }
    }

    private static void sync(PreferenceManager preferenceManager, String key) {
        Preference pref = preferenceManager.findPreference(key);
        if (pref instanceof ListPreference) {
            ListPreference listPref = (ListPreference) pref;
            pref.setSummary(listPref.getEntry());
        }
    }

    /**
     * Migrates boolean preferences to string preferences.
     *
     * @param context The application context.
     */
    public static void migrate(Context context) {
        SharedPreferences sp = PreferenceStore.defaultPreferences(context);
        SharedPreferences.Editor editor = sp.edit();
        for (BoolToStringPref pref : PREF_MIGRATION) {
            if (pref.isChanged(context, sp)) {
                editor.putString(context.getString(pref.newKey), context.getString(pref.newValue));
            }

            if (pref.hasOldValue(context, sp)) {
                editor.remove(context.getString(pref.oldKey));
            }
        }

        editor.apply();
    }

    /**
     * Checks if the list item view is a card view.
     *
     * @param context The application context.
     * @return True if the list item view is a card view, false otherwise.
     */
    public static boolean isListItemCardView(Context context) {
        return DisplayPreferences.isListItemCardView(context);
    }

    /**
     * Checks if the search results are sorted by recent.
     *
     * @param context The application context.
     * @return True if the search results are sorted by recent, false otherwise.
     */
    public static boolean isSortByRecent(Context context) {
        return DisplayPreferences.isSortByRecent(context);
    }

    /**
     * Sets the search sort order.
     *
     * @param context  The application context.
     * @param byRecent True to sort by recent, false otherwise.
     */
    public static void setSortByRecent(Context context, boolean byRecent) {
        DisplayPreferences.setSortByRecent(context, byRecent);
    }

    /**
     * Gets the default story view mode.
     *
     * @param context The application context.
     * @return The default story view mode.
     */
    public static StoryViewMode getDefaultStoryView(Context context) {
        return DisplayPreferences.getDefaultStoryView(context);
    }

    /**
     * Checks if the external browser is enabled.
     *
     * @param context The application context.
     * @return True if the external browser is enabled, false otherwise.
     */
    public static boolean externalBrowserEnabled(Context context) {
        return InteractionPreferences.externalBrowserEnabled(context);
    }

    /**
     * Checks if color coding is enabled.
     *
     * @param context The application context.
     * @return True if color coding is enabled, false otherwise.
     */
    public static boolean colorCodeEnabled(Context context) {
        return DisplayPreferences.colorCodeEnabled(context);
    }

    /**
     * Gets the color code opacity.
     *
     * @param context The application context.
     * @return The color code opacity.
     */
    public static int colorCodeOpacity(Context context) {
        return DisplayPreferences.colorCodeOpacity(context);
    }

    /**
     * Checks if smooth scrolling is enabled.
     *
     * @param context The application context.
     * @return True if smooth scrolling is enabled, false otherwise.
     */
    public static boolean smoothScrollEnabled(Context context) {
        return DisplayPreferences.smoothScrollEnabled(context);
    }

    /**
     * Checks if the thread indicator is enabled.
     *
     * @param context The application context.
     * @return True if the thread indicator is enabled, false otherwise.
     */
    public static boolean threadIndicatorEnabled(Context context) {
        return DisplayPreferences.threadIndicatorEnabled(context);
    }

    /**
     * Checks if highlighting updated items is enabled.
     *
     * @param context The application context.
     * @return True if highlighting updated items is enabled, false otherwise.
     */
    public static boolean highlightUpdatedEnabled(Context context) {
        return DisplayPreferences.highlightUpdatedEnabled(context);
    }

    /**
     * Checks if items are automatically marked as viewed.
     *
     * @param context The application context.
     * @return True if items are automatically marked as viewed, false otherwise.
     */
    public static boolean autoMarkAsViewed(Context context) {
        return DisplayPreferences.autoMarkAsViewed(context);
    }

    /**
     * Checks if navigation is enabled.
     *
     * @param context The application context.
     * @return True if navigation is enabled, false otherwise.
     */
    public static boolean navigationEnabled(Context context) {
        return InteractionPreferences.navigationEnabled(context);
    }

    /**
     * Checks if navigation vibration is enabled.
     *
     * @param context The application context.
     * @return True if navigation vibration is enabled, false otherwise.
     */
    public static boolean navigationVibrationEnabled(Context context) {
        return InteractionPreferences.navigationVibrationEnabled(context);
    }

    /**
     * Checks if custom tabs are enabled.
     *
     * @param context The application context.
     * @return True if custom tabs are enabled, false otherwise.
     */
    public static boolean customTabsEnabled(Context context) {
        return InteractionPreferences.customTabsEnabled(context);
    }

    /**
     * Checks if the comment display is single page.
     *
     * @param context       The application context.
     * @param displayOption The display option.
     * @return True if the comment display is single page, false otherwise.
     */
    public static boolean isSinglePage(Context context, String displayOption) {
        return DisplayPreferences.isSinglePage(context, displayOption);
    }

    /**
     * Checks if comments are auto-expanded.
     *
     * @param context       The application context.
     * @param displayOption The display option.
     * @return True if comments are auto-expanded, false otherwise.
     */
    public static boolean isAutoExpand(Context context, String displayOption) {
        return DisplayPreferences.isAutoExpand(context, displayOption);
    }

    /**
     * Gets the comment display option.
     *
     * @param context The application context.
     * @return The comment display option.
     */
    public static String getCommentDisplayOption(Context context) {
        return DisplayPreferences.getCommentDisplayOption(context);
    }

    /**
     * Sets the popular range.
     *
     * @param context The application context.
     * @param range   The popular range.
     */
    public static void setPopularRange(Context context, @AlgoliaPopularClient.Range @NonNull String range) {
        InteractionPreferences.setPopularRange(context, range);
    }

    /**
     * Gets the popular range.
     *
     * @param context The application context.
     * @return The popular range.
     */
    @NonNull
    public static String getPopularRange(Context context) {
        return InteractionPreferences.getPopularRange(context);
    }

    /**
     * Gets the maximum number of lines for a comment.
     *
     * @param context The application context.
     * @return The maximum number of lines for a comment.
     */
    public static int getCommentMaxLines(Context context) {
        return DisplayPreferences.getCommentMaxLines(context);
    }

    /**
     * Gets the line height for comments.
     *
     * @param context The application context.
     * @return The line height for comments.
     */
    public static float getLineHeight(Context context) {
        return DisplayPreferences.getLineHeight(context);
    }

    /**
     * Gets the line height for readability mode.
     *
     * @param context The application context.
     * @return The line height for readability mode.
     */
    public static float getReadabilityLineHeight(Context context) {
        return DisplayPreferences.getReadabilityLineHeight(context);
    }

    /**
     * Checks if lazy loading is enabled.
     *
     * @param context The application context.
     * @return True if lazy loading is enabled, false otherwise.
     */
    public static boolean shouldLazyLoad(Context context) {
        return DisplayPreferences.shouldLazyLoad(context);
    }

    /**
     * Gets the username of the current user.
     *
     * @param context The application context.
     * @return The username of the current user.
     */
    public static String getUsername(Context context) {
        return AccountPreferences.getUsername(context);
    }

    /**
     * Sets the username of the current user.
     *
     * @param context  The application context.
     * @param username The username of the current user.
     */
    public static void setUsername(Context context, String username) {
        AccountPreferences.setUsername(context, username);
    }

    /**
     * Gets the launch screen preference.
     *
     * @param context The application context.
     * @return The launch screen preference.
     */
    @NonNull
    public static String getLaunchScreen(Context context) {
        return InteractionPreferences.getLaunchScreen(context);
    }

    /**
     * Checks if the launch screen is the last used screen.
     *
     * @param context The application context.
     * @return True if the launch screen is the last used screen, false otherwise.
     */
    public static boolean isLaunchScreenLast(Context context) {
        return InteractionPreferences.isLaunchScreenLast(context);
    }

    /**
     * Checks if ad blocking is enabled.
     *
     * @param context The application context.
     * @return True if ad blocking is enabled, false otherwise.
     */
    public static boolean adBlockEnabled(Context context) {
        return DisplayPreferences.adBlockEnabled(context);
    }

    /**
     * Saves a draft of a comment.
     *
     * @param context  The application context.
     * @param parentId The ID of the parent item.
     * @param draft    The draft content.
     */
    public static void saveDraft(Context context, String parentId, String draft) {
        AccountPreferences.saveDraft(context, parentId, draft);
    }

    /**
     * Gets a draft of a comment.
     *
     * @param context  The application context.
     * @param parentId The ID of the parent item.
     * @return The draft content.
     */
    public static String getDraft(Context context, String parentId) {
        return AccountPreferences.getDraft(context, parentId);
    }

    /**
     * Deletes a draft of a comment.
     *
     * @param context  The application context.
     * @param parentId The ID of the parent item.
     */
    public static void deleteDraft(Context context, String parentId) {
        AccountPreferences.deleteDraft(context, parentId);
    }

    /**
     * Clears all drafts.
     *
     * @param context The application context.
     */
    public static void clearDrafts(Context context) {
        AccountPreferences.clearDrafts(context);
    }

    /**
     * Checks if the release notes have been seen.
     *
     * @param context The application context.
     * @return True if the release notes have been seen, false otherwise.
     */
    public static boolean isReleaseNotesSeen(Context context) {
        if (sReleaseNotesSeen == null) {
            PackageInfo info = null;
            try {
                info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            } catch (PackageManager.NameNotFoundException e) {
                Log.w("Preferences", "Failed to get package info", e);
            }
            // considered seen if first time install or last seen release is up to date
            if (info != null && info.firstInstallTime == info.lastUpdateTime) {
                setReleaseNotesSeen(context);
            } else {
                sReleaseNotesSeen = PreferenceStore.getInt(context, R.string.pref_latest_release, 0) >= BuildConfig.LATEST_RELEASE;
            }
        }
        return sReleaseNotesSeen;
    }

    /**
     * Sets the release notes as seen.
     *
     * @param context The application context.
     */
    public static void setReleaseNotesSeen(Context context) {
        sReleaseNotesSeen = true;
        PreferenceStore.setInt(context, R.string.pref_latest_release, BuildConfig.LATEST_RELEASE);
    }

    /**
     * Checks if multi-window mode is enabled.
     *
     * @param context The application context.
     * @return True if multi-window mode is enabled, false otherwise.
     */
    public static boolean multiWindowEnabled(Context context) {
        return DisplayPreferences.multiWindowEnabled(context);
    }

    /**
     * Gets the swipe preferences for the list.
     *
     * @param context The application context.
     * @return The swipe preferences for the list.
     */
    public static SwipeAction[] getListSwipePreferences(Context context) {
        return DisplayPreferences.getListSwipePreferences(context);
    }

    /**
     * Resets all preferences to their default values.
     *
     * @param context The application context.
     */
    public static void reset(Context context) {
        PreferenceStore.clear(context);
    }

    public static void registerPreferenceChangeListener(
            Context context, SharedPreferences.OnSharedPreferenceChangeListener listener) {
        PreferenceStore.registerListener(context, listener);
    }

    public static void unregisterPreferenceChangeListener(
            Context context, SharedPreferences.OnSharedPreferenceChangeListener listener) {
        PreferenceStore.unregisterListener(context, listener);
    }

    @Synthetic
    static boolean get(Context context, @StringRes int key, boolean defaultValue) {
        return PreferenceStore.getBoolean(context, key, defaultValue);
    }

    @Synthetic
    static String get(Context context, @StringRes int key, String defaultValue) {
        return PreferenceStore.getString(context, context.getString(key), defaultValue);
    }

    @Synthetic
    static void set(Context context, @StringRes int key, boolean value) {
        PreferenceStore.setBoolean(context, key, value);
    }

    public static class BoolToStringPref {
        @Synthetic
        final int oldKey;
        private final boolean oldDefault;
        @Synthetic
        final int newKey;
        @Synthetic
        final int newValue;

        @Synthetic
        BoolToStringPref(@StringRes int oldKey, boolean oldDefault,
                @StringRes int newKey, @StringRes int newValue) {
            this.oldKey = oldKey;
            this.oldDefault = oldDefault;
            this.newKey = newKey;
            this.newValue = newValue;
        }

        @Synthetic
        boolean isChanged(Context context, SharedPreferences sp) {
            return hasOldValue(context, sp) &&
                    sp.getBoolean(context.getString(oldKey), oldDefault) != oldDefault;
        }

        @Synthetic
        boolean hasOldValue(Context context, SharedPreferences sp) {
            return sp.contains(context.getString(oldKey));
        }
    }

    @PublicApi
    public static class Theme {

        public static void apply(Context context, boolean dialogTheme, boolean isTranslucent) {
            ThemePreference.ThemeSpec themeSpec = getTheme(context, isTranslucent);
            context.setTheme(themeSpec.theme);
            if (themeSpec.themeOverrides >= 0) {
                context.getTheme().applyStyle(themeSpec.themeOverrides, true);
            }
            if (dialogTheme) {
                context.setTheme(AppUtils.getThemedResId(context, androidx.appcompat.R.attr.alertDialogTheme));
            }
        }

        public static boolean isDynamicColor(Context context) {
            return get(context, R.string.pref_dynamic_color, true);
        }

        static @Nullable String getTypeface(Context context) {
            return get(context, R.string.pref_font, null);
        }

        static @Nullable String getReadabilityTypeface(Context context) {
            String typefaceName = get(context, R.string.pref_readability_font, null);
            if (TextUtils.isEmpty(typefaceName)) {
                return getTypeface(context);
            }
            return typefaceName;
        }

        public static @StyleRes int resolveTextSize(String choice) {
            switch (Integer.parseInt(choice)) {
                case -1:
                    return R.style.AppTextSize_XSmall;
                case 0:
                default:
                    return R.style.AppTextSize;
                case 1:
                    return R.style.AppTextSize_Medium;
                case 2:
                    return R.style.AppTextSize_Large;
                case 3:
                    return R.style.AppTextSize_XLarge;
            }
        }

        public static @StyleRes int resolvePreferredTextSize(Context context) {
            return resolveTextSize(getPreferredTextSize(context));
        }

        static @StyleRes int resolvePreferredReadabilityTextSize(Context context) {
            return resolveTextSize(getPreferredReadabilityTextSize(context));
        }

        public static int getAutoDayNightMode(Context context) {
            return getTheme(context, false) instanceof ThemePreference.DayNightSpec &&
                    get(context, R.string.pref_daynight_auto, false) ? AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                            : AppCompatDelegate.MODE_NIGHT_NO;
        }

        public static void disableAutoDayNight(Context context) {
            set(context, R.string.pref_daynight_auto, false);
        }

        private static @NonNull String getPreferredReadabilityTextSize(Context context) {
            String choice = get(context, R.string.pref_readability_text_size, null);
            if (TextUtils.isEmpty(choice)) {
                return getPreferredTextSize(context);
            }
            return choice;
        }

        private static @NonNull String getPreferredTextSize(Context context) {
            return get(context, R.string.pref_text_size, String.valueOf(0));
        }

        private static ThemePreference.ThemeSpec getTheme(Context context, boolean isTransulcent) {
            return ThemePreference.getTheme(get(context, R.string.pref_theme, null), isTransulcent);
        }
    }

    @PublicApi
    public static class Offline {

        public static boolean isEnabled(Context context) {
            return get(context, R.string.pref_saved_item_sync, false);
        }

        public static boolean isCommentsEnabled(Context context) {
            return isEnabled(context) &&
                    get(context, R.string.pref_offline_comments, true);
        }

        public static boolean isArticleEnabled(Context context) {
            return isEnabled(context) &&
                    get(context, R.string.pref_offline_article, true);
        }

        public static boolean isReadabilityEnabled(Context context) {
            return isEnabled(context) &&
                    get(context, R.string.pref_offline_readability, true);
        }

        public static boolean currentConnectionEnabled(Context context) {
            return !isWifiOnly(context) || AppUtils.isOnWiFi(context);
        }

        public static boolean isNotificationEnabled(Context context) {
            return get(context, R.string.pref_offline_notification, false);
        }

        public static boolean isWifiOnly(Context context) {
            String wifiValue = context.getString(R.string.offline_data_wifi);
            return TextUtils.equals(wifiValue, get(context, R.string.pref_offline_data, wifiValue));
        }
    }

    public static class Observable {
        private static volatile Set<String> CONTEXT_KEYS;
        private final Map<String, Integer> mSubscribedKeys = new HashMap<>();
        private final SharedPreferences.OnSharedPreferenceChangeListener mListener = (sharedPreferences, key) -> {
            if (mSubscribedKeys.containsKey(key)) {
                notifyChanged(mSubscribedKeys.get(key), CONTEXT_KEYS.contains(key));
            }
        };
        private Observer mObserver;

        public void subscribe(Context context, @NonNull Observer observer, @NonNull int... preferenceKeys) {
            ensureContextKeys(context);
            setSubscription(context, preferenceKeys);
            mObserver = observer;
            PreferenceStore.registerListener(context, mListener);
        }

        public void unsubscribe(Context context) {
            PreferenceStore.unregisterListener(context, mListener);
        }

        private void setSubscription(Context context, int[] preferenceKeys) {
            mSubscribedKeys.clear();
            for (int key : preferenceKeys) {
                mSubscribedKeys.put(context.getString(key), key);
            }
        }

        private void notifyChanged(int key, boolean contextChanged) {
            if (mObserver != null) {
                mObserver.onPreferenceChanged(key, contextChanged);
            }
        }

        @SuppressLint("UseSparseArrays")
        private void ensureContextKeys(Context context) {
            if (CONTEXT_KEYS != null) {
                return;
            }
            synchronized (Observable.class) {
                if (CONTEXT_KEYS != null) {
                    return;
                }
                Set<String> contextKeys = new HashSet<>();
                contextKeys.add(context.getString(R.string.pref_theme));
                contextKeys.add(context.getString(R.string.pref_text_size));
                contextKeys.add(context.getString(R.string.pref_font));
                contextKeys.add(context.getString(R.string.pref_daynight_auto));
                CONTEXT_KEYS = contextKeys;
            }
        }
    }

    public interface Observer {
        void onPreferenceChanged(@StringRes int key, boolean contextChanged);
    }
}
