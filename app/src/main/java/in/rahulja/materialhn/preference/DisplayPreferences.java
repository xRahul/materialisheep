package in.rahulja.materialhn.preference;

import android.content.Context;
import android.text.TextUtils;
import in.rahulja.materialhn.Preferences;
import in.rahulja.materialhn.R;

/** Display, layout, comment and list-swipe preferences. */
public final class DisplayPreferences {

    private DisplayPreferences() {
    }

    public static boolean isListItemCardView(Context context) {
        return PreferenceStore.getBoolean(context, R.string.pref_list_item_view, false);
    }

    public static boolean isSortByRecent(Context context) {
        return PreferenceStore.getString(
                        context, R.string.pref_search_sort, R.string.pref_search_sort_value_recent)
                .equals(context.getString(R.string.pref_search_sort_value_recent));
    }

    public static void setSortByRecent(Context context, boolean byRecent) {
        PreferenceStore.setString(
                context,
                R.string.pref_search_sort,
                context.getString(
                        byRecent
                                ? R.string.pref_search_sort_value_recent
                                : R.string.pref_search_sort_value_default));
    }

    public static Preferences.StoryViewMode getDefaultStoryView(Context context) {
        String pref =
                PreferenceStore.getString(
                        context,
                        R.string.pref_story_display,
                        R.string.pref_story_display_value_article);
        if (TextUtils.equals(
                context.getString(R.string.pref_story_display_value_comments), pref)) {
            return Preferences.StoryViewMode.Comment;
        }
        if (TextUtils.equals(
                context.getString(R.string.pref_story_display_value_readability), pref)) {
            return Preferences.StoryViewMode.Readability;
        }
        return Preferences.StoryViewMode.Article;
    }

    public static boolean colorCodeEnabled(Context context) {
        return PreferenceStore.getBoolean(context, R.string.pref_color_code, true);
    }

    public static int colorCodeOpacity(Context context) {
        return PreferenceStore.getInt(context, R.string.pref_color_code_opacity, 100);
    }

    public static boolean smoothScrollEnabled(Context context) {
        return PreferenceStore.getBoolean(context, R.string.pref_smooth_scroll, true);
    }

    public static boolean threadIndicatorEnabled(Context context) {
        return PreferenceStore.getBoolean(context, R.string.pref_thread_indicator, true);
    }

    public static boolean highlightUpdatedEnabled(Context context) {
        return PreferenceStore.getBoolean(context, R.string.pref_highlight_updated, true);
    }

    public static boolean autoMarkAsViewed(Context context) {
        return PreferenceStore.getBoolean(context, R.string.pref_auto_viewed, false);
    }

    public static boolean isSinglePage(Context context, String displayOption) {
        return !TextUtils.equals(
                displayOption, context.getString(R.string.pref_comment_display_value_multiple));
    }

    public static boolean isAutoExpand(Context context, String displayOption) {
        return TextUtils.equals(
                displayOption, context.getString(R.string.pref_comment_display_value_single));
    }

    public static String getCommentDisplayOption(Context context) {
        return PreferenceStore.getString(
                context,
                R.string.pref_comment_display,
                R.string.pref_comment_display_value_single);
    }

    public static int getCommentMaxLines(Context context) {
        String maxLinesString =
                PreferenceStore.getString(context, R.string.pref_max_lines, (String) null);
        int maxLines = maxLinesString == null ? -1 : Integer.parseInt(maxLinesString);
        if (maxLines < 0) {
            maxLines = Integer.MAX_VALUE;
        }
        return maxLines;
    }

    public static float getLineHeight(Context context) {
        return PreferenceStore.getFloatFromString(context, R.string.pref_line_height, 1.0f);
    }

    public static float getReadabilityLineHeight(Context context) {
        return PreferenceStore.getFloatFromString(
                context, R.string.pref_readability_line_height, 1.0f);
    }

    public static boolean shouldLazyLoad(Context context) {
        return PreferenceStore.getBoolean(context, R.string.pref_lazy_load, true);
    }

    public static boolean adBlockEnabled(Context context) {
        return PreferenceStore.getBoolean(context, R.string.pref_ad_block, true);
    }

    public static boolean multiWindowEnabled(Context context) {
        return !TextUtils.equals(
                context.getString(R.string.pref_multi_window_value_none),
                PreferenceStore.getString(
                        context,
                        R.string.pref_multi_window,
                        R.string.pref_multi_window_value_none));
    }

    public static Preferences.SwipeAction[] getListSwipePreferences(Context context) {
        String left =
                PreferenceStore.getString(
                        context, R.string.pref_list_swipe_left, R.string.swipe_save);
        String right =
                PreferenceStore.getString(
                        context, R.string.pref_list_swipe_right, R.string.swipe_vote);
        return new Preferences.SwipeAction[] {
            parseSwipeAction(left), parseSwipeAction(right)
        };
    }

    private static Preferences.SwipeAction parseSwipeAction(String value) {
        try {
            return Preferences.SwipeAction.valueOf(value);
        } catch (IllegalArgumentException | NullPointerException e) {
            return Preferences.SwipeAction.None;
        }
    }
}
