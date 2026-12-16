package in.rahulja.materialhn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.preference.PreferenceManager;
import androidx.test.core.app.ApplicationProvider;
import in.rahulja.materialhn.data.AlgoliaPopularClient;
import java.util.Map;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class PreferencesTest {

  private Context context;
  private SharedPreferences sharedPreferences;

  @Before
  public void setUp() {
    context = ApplicationProvider.getApplicationContext();
    sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context);
    Preferences.reset(context);
    Preferences.clearDrafts(context);
    Preferences.sReleaseNotesSeen = null;
  }

  private void putBoolean(int keyRes, boolean value) {
    sharedPreferences.edit().putBoolean(context.getString(keyRes), value).commit();
  }

  private void putString(int keyRes, String value) {
    sharedPreferences.edit().putString(context.getString(keyRes), value).commit();
  }

  private void putInt(int keyRes, int value) {
    sharedPreferences.edit().putInt(context.getString(keyRes), value).commit();
  }

  @Test
  public void testIsListItemCardView() {
    assertFalse(Preferences.isListItemCardView(context));
    putBoolean(R.string.pref_list_item_view, true);
    assertTrue(Preferences.isListItemCardView(context));
    putBoolean(R.string.pref_list_item_view, false);
    assertFalse(Preferences.isListItemCardView(context));
  }

  @Test
  public void testIsSortByRecent() {
    assertTrue(Preferences.isSortByRecent(context));
    putString(
        R.string.pref_search_sort, context.getString(R.string.pref_search_sort_value_default));
    assertFalse(Preferences.isSortByRecent(context));
  }

  @Test
  public void testSetSortByRecent() {
    Preferences.setSortByRecent(context, true);
    assertTrue(Preferences.isSortByRecent(context));
    Preferences.setSortByRecent(context, false);
    assertFalse(Preferences.isSortByRecent(context));
  }

  @Test
  public void testDisplayPreferencesDefaultsAndRoundTrip() {
    assertFalse(Preferences.externalBrowserEnabled(context));
    assertTrue(Preferences.colorCodeEnabled(context));
    assertEquals(100, Preferences.colorCodeOpacity(context));
    assertTrue(Preferences.smoothScrollEnabled(context));
    assertTrue(Preferences.threadIndicatorEnabled(context));
    assertTrue(Preferences.highlightUpdatedEnabled(context));
    assertFalse(Preferences.autoMarkAsViewed(context));
    assertTrue(Preferences.shouldLazyLoad(context));
    assertTrue(Preferences.adBlockEnabled(context));
    assertFalse(Preferences.multiWindowEnabled(context));
    assertEquals(Preferences.StoryViewMode.Article, Preferences.getDefaultStoryView(context));
    assertEquals("single", Preferences.getCommentDisplayOption(context));
    assertEquals(Integer.MAX_VALUE, Preferences.getCommentMaxLines(context));
    assertEquals(1.0f, Preferences.getLineHeight(context), 0.001f);
    assertEquals(1.0f, Preferences.getReadabilityLineHeight(context), 0.001f);

    putBoolean(R.string.pref_external, true);
    putBoolean(R.string.pref_color_code, false);
    putInt(R.string.pref_color_code_opacity, 55);
    putBoolean(R.string.pref_smooth_scroll, false);
    putBoolean(R.string.pref_thread_indicator, false);
    putBoolean(R.string.pref_highlight_updated, false);
    putBoolean(R.string.pref_auto_viewed, true);
    putBoolean(R.string.pref_lazy_load, false);
    putBoolean(R.string.pref_ad_block, false);
    putString(R.string.pref_multi_window, context.getString(R.string.pref_multi_window_value_one));
    putString(
        R.string.pref_story_display, context.getString(R.string.pref_story_display_value_comments));
    putString(
        R.string.pref_comment_display,
        context.getString(R.string.pref_comment_display_value_multiple));
    putString(R.string.pref_max_lines, "5");
    putString(R.string.pref_line_height, "1.5");
    putString(R.string.pref_readability_line_height, "2.0");

    assertTrue(Preferences.externalBrowserEnabled(context));
    assertFalse(Preferences.colorCodeEnabled(context));
    assertEquals(55, Preferences.colorCodeOpacity(context));
    assertFalse(Preferences.smoothScrollEnabled(context));
    assertFalse(Preferences.threadIndicatorEnabled(context));
    assertFalse(Preferences.highlightUpdatedEnabled(context));
    assertTrue(Preferences.autoMarkAsViewed(context));
    assertFalse(Preferences.shouldLazyLoad(context));
    assertFalse(Preferences.adBlockEnabled(context));
    assertTrue(Preferences.multiWindowEnabled(context));
    assertEquals(Preferences.StoryViewMode.Comment, Preferences.getDefaultStoryView(context));
    assertEquals("multiple", Preferences.getCommentDisplayOption(context));
    assertEquals(5, Preferences.getCommentMaxLines(context));
    assertEquals(1.5f, Preferences.getLineHeight(context), 0.001f);
    assertEquals(2.0f, Preferences.getReadabilityLineHeight(context), 0.001f);

    putString(
        R.string.pref_story_display,
        context.getString(R.string.pref_story_display_value_readability));
    assertEquals(Preferences.StoryViewMode.Readability, Preferences.getDefaultStoryView(context));
    putString(R.string.pref_line_height, "not-a-float");
    assertEquals(1.0f, Preferences.getLineHeight(context), 0.001f);
  }

  @Test
  public void testCommentDisplayOptionHelpers() {
    assertTrue(
        Preferences.isSinglePage(
            context, context.getString(R.string.pref_comment_display_value_single)));
    assertFalse(
        Preferences.isSinglePage(
            context, context.getString(R.string.pref_comment_display_value_multiple)));
    assertTrue(
        Preferences.isAutoExpand(
            context, context.getString(R.string.pref_comment_display_value_single)));
    assertFalse(
        Preferences.isAutoExpand(
            context, context.getString(R.string.pref_comment_display_value_multiple)));
  }

  @Test
  public void testNavigationAndLaunchScreenPreferences() {
    assertFalse(Preferences.navigationEnabled(context));
    assertTrue(Preferences.navigationVibrationEnabled(context));
    assertTrue(Preferences.customTabsEnabled(context));
    assertEquals(
        context.getString(R.string.pref_launch_screen_value_top),
        Preferences.getLaunchScreen(context));
    assertFalse(Preferences.isLaunchScreenLast(context));

    putBoolean(R.string.pref_navigation, true);
    putBoolean(R.string.pref_navigation_vibrate, false);
    putBoolean(R.string.pref_custom_tab, false);
    putString(
        R.string.pref_launch_screen, context.getString(R.string.pref_launch_screen_value_last));

    assertTrue(Preferences.navigationEnabled(context));
    assertFalse(Preferences.navigationVibrationEnabled(context));
    assertFalse(Preferences.customTabsEnabled(context));
    assertTrue(Preferences.isLaunchScreenLast(context));
  }

  @Test
  public void testPopularRangeAndUsername() {
    assertEquals(AlgoliaPopularClient.LAST_24H, Preferences.getPopularRange(context));
    Preferences.setPopularRange(context, AlgoliaPopularClient.PAST_WEEK);
    assertEquals(AlgoliaPopularClient.PAST_WEEK, Preferences.getPopularRange(context));

    assertNull(Preferences.getUsername(context));
    Preferences.setUsername(context, "alice");
    assertEquals("alice", Preferences.getUsername(context));
  }

  @Test
  public void testDraftsRoundTrip() {
    assertNull(Preferences.getDraft(context, "parent-1"));
    Preferences.saveDraft(context, "parent-1", "first draft");
    assertEquals("first draft", Preferences.getDraft(context, "parent-1"));
    Preferences.saveDraft(context, "parent-1", "updated draft");
    assertEquals("updated draft", Preferences.getDraft(context, "parent-1"));
    Preferences.deleteDraft(context, "parent-1");
    assertNull(Preferences.getDraft(context, "parent-1"));

    Preferences.saveDraft(context, "a", "one");
    Preferences.saveDraft(context, "b", "two");
    Preferences.clearDrafts(context);
    assertNull(Preferences.getDraft(context, "a"));
    assertNull(Preferences.getDraft(context, "b"));
  }

  @Test
  public void testSwipePreferencesAndParsing() {
    Preferences.SwipeAction[] defaults = Preferences.getListSwipePreferences(context);
    assertEquals(Preferences.SwipeAction.Save, defaults[0]);
    assertEquals(Preferences.SwipeAction.Vote, defaults[1]);

    putString(R.string.pref_list_swipe_left, "Share");
    putString(R.string.pref_list_swipe_right, "NotARealAction");
    Preferences.SwipeAction[] custom = Preferences.getListSwipePreferences(context);
    assertEquals(Preferences.SwipeAction.Share, custom[0]);
    assertEquals(Preferences.SwipeAction.None, custom[1]);
  }

  @Test
  public void testResetClearsAllPreferences() {
    Preferences.setUsername(context, "alice");
    putBoolean(R.string.pref_navigation, true);
    Preferences.reset(context);
    assertNull(Preferences.getUsername(context));
    assertFalse(Preferences.navigationEnabled(context));
  }

  @Test
  public void testMigrateBoolToStringPreferencesIsIdempotent() {
    sharedPreferences
        .edit()
        .putBoolean(context.getString(R.string.pref_item_click), true)
        .putBoolean(context.getString(R.string.pref_item_search_recent), false)
        .commit();

    Preferences.migrate(context);

    assertEquals(
        context.getString(R.string.pref_story_display_value_comments),
        sharedPreferences.getString(context.getString(R.string.pref_story_display), null));
    assertEquals(
        context.getString(R.string.pref_search_sort_value_default),
        sharedPreferences.getString(context.getString(R.string.pref_search_sort), null));
    assertFalse(sharedPreferences.contains(context.getString(R.string.pref_item_click)));
    assertFalse(sharedPreferences.contains(context.getString(R.string.pref_item_search_recent)));

    Map<String, ?> afterFirst = sharedPreferences.getAll();
    Preferences.migrate(context);
    assertEquals(afterFirst, sharedPreferences.getAll());
  }

  @Test
  public void testReleaseNotesSeen() {
    Preferences.setReleaseNotesSeen(context);
    assertTrue(Preferences.isReleaseNotesSeen(context));
  }

  @Test
  public void testOfflineSettings() {
    assertFalse(Preferences.Offline.isEnabled(context));
    assertFalse(Preferences.Offline.isCommentsEnabled(context));
    assertFalse(Preferences.Offline.isArticleEnabled(context));
    assertFalse(Preferences.Offline.isReadabilityEnabled(context));
    assertFalse(Preferences.Offline.isNotificationEnabled(context));
    assertTrue(Preferences.Offline.isWifiOnly(context));

    putBoolean(R.string.pref_saved_item_sync, true);
    putBoolean(R.string.pref_offline_comments, false);
    putBoolean(R.string.pref_offline_article, false);
    putBoolean(R.string.pref_offline_readability, false);
    putBoolean(R.string.pref_offline_notification, true);
    putString(R.string.pref_offline_data, context.getString(R.string.pref_offline_data_always));

    assertTrue(Preferences.Offline.isEnabled(context));
    assertFalse(Preferences.Offline.isCommentsEnabled(context));
    assertFalse(Preferences.Offline.isArticleEnabled(context));
    assertFalse(Preferences.Offline.isReadabilityEnabled(context));
    assertTrue(Preferences.Offline.isNotificationEnabled(context));
    assertFalse(Preferences.Offline.isWifiOnly(context));
  }

  @Test
  public void testThemeHelpers() {
    assertTrue(Preferences.Theme.isDynamicColor(context));
    putBoolean(R.string.pref_dynamic_color, false);
    assertFalse(Preferences.Theme.isDynamicColor(context));

    assertEquals(R.style.AppTextSize, Preferences.Theme.resolveTextSize("0"));
    assertEquals(R.style.AppTextSize_Large, Preferences.Theme.resolveTextSize("2"));
    assertEquals(R.style.AppTextSize_XSmall, Preferences.Theme.resolveTextSize("-1"));

    assertNull(Preferences.Theme.getTypeface(context));
    putString(R.string.pref_font, "serif");
    assertEquals("serif", Preferences.Theme.getTypeface(context));
    assertEquals("serif", Preferences.Theme.getReadabilityTypeface(context));
    putString(R.string.pref_readability_font, "monospace");
    assertEquals("monospace", Preferences.Theme.getReadabilityTypeface(context));
  }
}
