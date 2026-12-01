# Material HN — Widget Placement & Article Scroll Fix Plan

> **Status:** executed on 2026-12-01, commit `fix(widget,item)` on `master`; shipped as
> v4.7.1. Continuation of the Antigravity conversation `7d9f5b86` ("Fix Widget
> Disappearance And Scroll Issue") whose plan was never written to disk. Scope is fixed by
> the owner's two reports; nothing below adds features.

**Reported symptoms (owner, Pixel 7a):**

1. Adding the home-screen widget makes it vanish right after placement.
2. Swiping between the Article and Comments tabs interferes with the web page scroll; the
   owner wants tab clicks to switch views and scrolling to belong to the page only.
3. In the article view, scrolling hides the top part of the screen erratically.

**Tech stack:** AGP 9.2.1, Gradle 9.7.1, JDK 21, Kotlin 2.3.21 / KSP 2.3.8, Java + Kotlin,
Dagger 2, Robolectric, `targetSdk 36`.

---

## 1. Root causes

### 1.1 Widget disappears after placement

`WidgetConfigActivity.configure()` runs on the UI thread and calls
`WidgetHelper.configure()` → `update()` → `ItemManager.getStories(..., MODE_NETWORK)` and
`getItem(..., MODE_NETWORK)`. Those are blocking Retrofit `.execute()` calls
(`@WorkerThread`). Android's BlockGuard throws `NetworkOnMainThreadException`, which is a
`RuntimeException` and therefore not caught by the `IOException` handlers in
`HackerNewsClient`. The configuration activity dies before `setResult(RESULT_OK)`; the
launcher only sees `RESULT_CANCELED` and calls `deleteAppWidgetId()`, so the widget is
removed as soon as it was dropped.

This is the same contract the Android widget documentation states: a configuration
activity must do its I/O off the main thread and must not finish without a result.

Secondary, same bug class as upstream commit `3ba2700b` ("Fix broken Nova launcher
widgets"): `item_widget.xml` and `item_widget_light.xml` set
`android:theme="@style/Theme.AppCompat"` / `Theme.AppCompat.Light`. Remote views are
inflated by the launcher process, and the AppCompat theme is what broke widget inflation
in that commit. The root widget layouts were switched to `@android:style/Theme` then; the
two item layouts were missed.

### 1.2 Article/comments swipe fighting the web page

`ItemActivity` and `BaseListActivity` call `mViewPager.setUserInputEnabled(!mFullscreen)`,
so `ViewPager2` steals horizontal drags from the `WebView` whenever the user is not in
fullscreen. The owner wants the pager to never take touch input; tab clicks already change
pages programmatically through `TabLayoutMediator`.

### 1.3 Erratic top-bar hiding in the article view

`WebFragment.attachScrollListener()` feeds raw `WebView` scroll deltas into
`AppBarScrollSync`, which calls `AppBarLayout.setExpanded(true/false)`. A stock `WebView`
is not a `NestedScrollingChild`, so this is not a nested scroll: it is a programmatic
expand/collapse that re-measures the pager (`ScrollingViewBehavior`) while Chromium is
scrolling, which produces the jumpy header and the clipped top of the page. In the
multi-pane layout the same sync drives the *list* activity's app bar from inside the detail
pager, which is worse.

The comments page needs nothing here: its `RecyclerView` implements nested scrolling and
collapses the app bar natively.

---

## 2. Fixes

| # | File | Change |
|---|------|--------|
| 1 | `appwidget/WidgetConfigActivity.java` | Run `WidgetHelper.configure()` on a background thread, always `setResult(RESULT_OK)` + `finish()` on the UI thread, swallow-and-log a failed update so the widget is still bound and refreshed later by `WidgetRefreshJobService`. |
| 2 | `res/layout/item_widget.xml` | `android:theme` → `@android:style/Theme`. |
| 3 | `res/layout/item_widget_light.xml` | `android:theme` → `@android:style/Theme.Light`. |
| 4 | `WebFragment.java` | Drop `AppBarScrollSync` (field, creation, `expand()` on load, scroll listener). |
| 5 | `widget/AppBarScrollSync.kt`, `widget/AppBarScrollSyncTest.kt` | Delete; no other user. |
| 6 | `ItemActivity.java`, `BaseListActivity.java` | `setUserInputEnabled(false)` so only tab clicks change pages. |

Deliberately skipped:

- `appwidget_info.xml` `targetCellWidth`/`targetCellHeight`: no evidence of grid rejection
  on this device, and it changes the default footprint.
- Migrating the WebView to `NestedScrollingChild3`: the owner asked for the header to stop
  moving, not for a Material collapse.
- Parallelising the per-item network fetches: the work is now off the main thread and the
  refresh job already bounds it.

---

## 3. Verification

Results on 2026-12-01:

1. `./gradlew :app:testDebugUnitTest` — **273 tests, 0 failures**, including a new
   `WidgetLayoutThemeTest` guard. The guard was proven to fail when `item_widget.xml` was
   temporarily changed back to `@style/Theme.AppCompat`.
2. `./gradlew :app:lintDebug` — **0 errors**, 47 pre-existing warnings, 12 hints.
3. `./gradlew :app:assembleDebug` — **BUILD SUCCESSFUL**.
4. `grep -rn setUserInputEnabled app/src/main/java` — only the two constant `false` calls.
5. `grep -rn AppBarScrollSync app/src` — no matches.

`HackerNewsClientPerformanceTest.testGetItemsPerformance` failed once when the test task
ran in parallel with lint and assemble (426 ms against a 400 ms budget) and passed on the
standalone run; it is a timing-sensitive test, untouched by this change.

No device is attached to this machine, so on-device widget placement and scroll behaviour
cannot be exercised here; see the manual checklist.

---

## 4. Ship

1. Commit on `master` (fix commit + release commit).
2. Bump `version.properties` to 4.7.1 / 104, tag `v4.7.1`.
3. `git push origin master`, `git push origin v4.7.1`; the release workflow builds and
   publishes the signed APK.
4. Watch the run with `gh run list -R xRahul/materialisheep` until it succeeds.

---

## 5. Manual steps only the owner can do

1. Install the built APK on the Pixel 7a.
2. Long-press the home screen, add the Material HN widget, choose a section, confirm it
   stays on the launcher after placement, after a reboot, and after tapping refresh.
3. Open a story, confirm that horizontal swipes no longer change tabs, that the Article tab
   scrolls only the page, and that the header does not jump while scrolling.
4. Confirm tab clicks still switch Article ↔ Comments.
