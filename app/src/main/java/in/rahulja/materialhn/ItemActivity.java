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

import androidx.lifecycle.Observer;
import androidx.activity.OnBackPressedCallback;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.tabs.TabLayoutMediator;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.android.material.appbar.AppBarLayout;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.tabs.TabLayout;
import androidx.core.content.IntentCompat;
import androidx.core.os.BundleCompat;
import androidx.fragment.app.Fragment;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.appcompat.app.ActionBar;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.HapticFeedbackConstants;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.ref.WeakReference;

import javax.inject.Inject;
import javax.inject.Named;
import io.reactivex.rxjava3.disposables.CompositeDisposable;

import static in.rahulja.materialhn.DataModule.HN;
import in.rahulja.materialhn.accounts.UserServices;
import in.rahulja.materialhn.annotation.Synthetic;
import in.rahulja.materialhn.data.FavoriteManager;
import in.rahulja.materialhn.data.Item;
import in.rahulja.materialhn.data.ItemManager;
import in.rahulja.materialhn.data.MaterialisticDatabase;
import in.rahulja.materialhn.data.ResponseListener;
import in.rahulja.materialhn.data.SessionManager;
import in.rahulja.materialhn.data.WebItem;
import in.rahulja.materialhn.widget.ItemPagerAdapter;
import in.rahulja.materialhn.widget.NavFloatingActionButton;
import in.rahulja.materialhn.widget.PopupMenu;

/**
 * Activity that displays a single item in a {@link ViewPager2}.
 */
public class ItemActivity extends ThemedActivity implements ItemFragment.ItemChangedListener {

    public static final String EXTRA_ITEM = ItemActivity.class.getName() + ".EXTRA_ITEM";
    public static final String EXTRA_CACHE_MODE = ItemActivity.class.getName() + ".EXTRA_CACHE_MODE";
    public static final String EXTRA_OPEN_COMMENTS = ItemActivity.class.getName() + ".EXTRA_OPEN_COMMENTS";
    private static final String PARAM_ID = "id";
    private static final String STATE_ITEM = "state:item";
    private static final String STATE_ITEM_ID = "state:itemId";
    private static final String STATE_FULLSCREEN = "state:fullscreen";
    @Synthetic
    WebItem mItem;
    @Synthetic
    String mItemId = null;
    @Synthetic
    ImageView mBookmark;
    private boolean mExternalBrowser;
    private Preferences.StoryViewMode mStoryViewMode;
    @Inject
    @Named(HN)
    ItemManager mItemManager;
    private final CompositeDisposable mDisposables = new CompositeDisposable();
    @Inject
    FavoriteManager mFavoriteManager;
    @Inject
    AlertDialogBuilder mAlertDialogBuilder;
    @Inject
    PopupMenu mPopupMenu;
    @Inject
    UserServices mUserServices;
    @Inject
    SessionManager mSessionManager;
    @Inject
    CustomTabsDelegate mCustomTabsDelegate;
    @Inject
    KeyDelegate mKeyDelegate;
    @Inject MaterialisticDatabase mDatabase;
    private TabLayout mTabLayout;
    @Synthetic
    AppBarLayout mAppBar;
    @Synthetic
    CoordinatorLayout mCoordinatorLayout;
    private ImageButton mVoteButton;
    private FloatingActionButton mReplyButton;
    private NavFloatingActionButton mNavButton;
    private ItemPagerAdapter mAdapter;
    private ViewPager2 mViewPager;
    private TabLayoutMediator mTabLayoutMediator;
    private ViewPager2.OnPageChangeCallback mPageChangeCallback;
    private View mItemError;
    private View mItemLoadingProgress;
    @Synthetic
    boolean mFullscreen;
    private FullscreenViewModel mFullscreenViewModel;
    private final Observer<Uri> mObserver = uri -> {
        if (mItem == null) {
            return;
        }
        if (uri == null) {
            return;
        }
        if (FavoriteManager.Companion.isCleared(uri)) {
            mItem.setFavorite(false);
            bindFavorite();
            return;
        }
        if (!TextUtils.equals(mItemId, uri.getLastPathSegment())) {
            return;
        }
        if (FavoriteManager.Companion.isAdded(uri) || FavoriteManager.Companion.isRemoved(uri)) {
            mItem.setFavorite(FavoriteManager.Companion.isAdded(uri));
            bindFavorite();
        }
    };
    private final OnBackPressedCallback mBackPressedCallback = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            mFullscreenViewModel.setFullscreen(false);
        }
    };
    private final Preferences.Observable mPreferenceObservable = new Preferences.Observable();
    private AppUtils.SystemUiHelper mSystemUiHelper;

    /**
     * Called when the activity is first created.
     *
     * @param savedInstanceState If the activity is being re-initialized after
     *                           previously being shut down then this Bundle
     *                           contains the data it most
     *                           recently supplied in
     *                           {@link #onSaveInstanceState(Bundle)}.
     *                           Otherwise it is null.
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (BuildConfig.DEBUG) {
            android.util.Log.d("ItemActivity", "onCreate: " + getIntent().getComponent());
        }
        super.onCreate(savedInstanceState);
        ((MaterialisticApplication) getApplication()).applicationComponent.inject(this);
        mExternalBrowser = Preferences.externalBrowserEnabled(this);
        if (getIntent().getBooleanExtra(EXTRA_OPEN_COMMENTS, false)) {
            mStoryViewMode = Preferences.StoryViewMode.Comment;
        } else {
            mStoryViewMode = Preferences.getDefaultStoryView(this);
        }
        setContentView(R.layout.activity_item);
        setSupportActionBar(findViewById(R.id.toolbar));
        // noinspection ConstantConditions
        getSupportActionBar().setDisplayOptions(ActionBar.DISPLAY_SHOW_HOME |
                ActionBar.DISPLAY_HOME_AS_UP);
        mSystemUiHelper = new AppUtils.SystemUiHelper(getWindow());
        mReplyButton = findViewById(R.id.reply_button);
        mNavButton = findViewById(R.id.navigation_button);
        mNavButton.setNavigable(direction -> {
            // if callback is fired navigable should not be null
            Fragment fragment = getFragment(0);
            if (fragment instanceof Navigable) {
                AppUtils.navigate(direction, mAppBar, (Navigable) fragment);
            }
        });
        mVoteButton = findViewById(R.id.vote_button);
        mBookmark = findViewById(R.id.bookmarked);
        mCoordinatorLayout = findViewById(R.id.content_frame);
        mAppBar = findViewById(R.id.appbar);
        mTabLayout = findViewById(R.id.tab_layout);
        mViewPager = findViewById(R.id.view_pager);
        mItemError = findViewById(R.id.item_error);
        mItemLoadingProgress = findViewById(R.id.item_loading_progress);
        View retryButton = findViewById(R.id.button_retry);
        if (retryButton != null) {
            retryButton.setOnClickListener(v -> loadItem());
        }
        AppUtils.toggleFab(mNavButton, false);
        AppUtils.toggleFab(mReplyButton, false);
        final Intent intent = getIntent();
        mDatabase.getLiveData().observe(this, mObserver);
        mPreferenceObservable.subscribe(this, this::onPreferenceChanged,
                R.string.pref_navigation);
        getOnBackPressedDispatcher().addCallback(this, mBackPressedCallback);
        mFullscreenViewModel = new androidx.lifecycle.ViewModelProvider(this).get(FullscreenViewModel.class);
        mFullscreenViewModel.getFullscreenEvent().observe(this, fullscreen -> {
            mFullscreen = fullscreen;
            setFullscreen();
        });
        if (savedInstanceState != null) {
            try {
                mItem = BundleCompat.getParcelable(savedInstanceState, STATE_ITEM, WebItem.class);
            } catch (RuntimeException e) {
                mItem = null;
            }
            mItemId = savedInstanceState.getString(STATE_ITEM_ID);
            mFullscreen = savedInstanceState.getBoolean(STATE_FULLSCREEN);
            mFullscreenViewModel.setFullscreen(mFullscreen);
        } else {
            if (Intent.ACTION_VIEW.equalsIgnoreCase(intent.getAction())) {
                mItemId = AppUtils.getDataUriId(intent, PARAM_ID);
            } else if (intent.hasExtra(EXTRA_ITEM)) {
                try {
                    mItem = IntentCompat.getParcelableExtra(intent, EXTRA_ITEM, WebItem.class);
                } catch (RuntimeException e) {
                    mItem = null;
                }
                if (mItem != null) {
                    mItemId = mItem.getId();
                }
            }
        }

        if (mItem != null) {
            androidx.core.view.ViewCompat.setTransitionName(findViewById(R.id.header_card_view), "story_" + mItem.getId());
            bindData(mItem);
    } else if (!TextUtils.isEmpty(mItemId)) {
      androidx.core.view.ViewCompat.setTransitionName(findViewById(R.id.header_card_view), "story_" + mItemId);
      loadItem();
    } else {
      // No item id and no item payload: nothing to show.
      finish();
      return;
    }
        if (!AppUtils.hasConnection(this)) {
            AppUtils.showSnackbar(mCoordinatorLayout, getSnackbarAnchor(), R.string.offline_notice, Snackbar.LENGTH_LONG);
        }
    }

    /**
     * Called when the activity is becoming visible to the user.
     */
    @Override
    protected void onStart() {
        super.onStart();
        mCustomTabsDelegate.bindCustomTabsService(this);
        mKeyDelegate.attach(this);
    }

    /**
     * Initialize the contents of the Activity's standard options menu.
     *
     * @param menu The options menu in which you place your items.
     * @return You must return true for the menu to be displayed;
     *         if you return false it will not be shown.
     */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_item, menu);
        return super.onCreateOptionsMenu(menu);
    }

    /**
     * Prepare the Screen's standard options menu to be displayed.
     *
     * @param menu The options menu as last shown or first initialized by
     *             onCreateOptionsMenu().
     * @return You must return true for the menu to be displayed;
     *         if you return false it will not be shown.
     */
    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem share = menu.findItem(R.id.menu_share);
        if (share != null) {
            share.setVisible(mItem != null);
        }
        MenuItem external = menu.findItem(R.id.menu_external);
        if (external != null) {
            external.setVisible(mItem != null);
        }
        return true;
    }

    /**
     * This hook is called whenever an item in your options menu is selected.
     *
     * @param item The menu item that was selected.
     * @return boolean Return false to allow normal menu processing to
     *         proceed, true to consume it here.
     */
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        if (item.getItemId() == R.id.menu_external) {
            if (mItem == null) {
                return true;
            }
            View anchor = findViewById(R.id.menu_external);
            AppUtils.openExternal(this, mPopupMenu, anchor == null ? findViewById(R.id.toolbar) : anchor, mItem,
                    mCustomTabsDelegate.getSession());
            return true;
        }
        if (item.getItemId() == R.id.menu_share) {
            if (mItem == null) {
                return true;
            }
            View anchor = findViewById(R.id.menu_share);
            AppUtils.share(this, mPopupMenu, anchor == null ? findViewById(R.id.toolbar) : anchor, mItem);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /**
     * Called to retrieve per-instance state from an activity before being killed
     * so that the state can be restored in {@link #onCreate(Bundle)} or
     * {@link #onRestoreInstanceState(Bundle)}.
     *
     * @param outState Bundle in which to place your saved state.
     */
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putParcelable(STATE_ITEM, mItem);
        outState.putString(STATE_ITEM_ID, mItemId);
        outState.putBoolean(STATE_FULLSCREEN, mFullscreen);
    }

    /**
     * Called when the activity is no longer visible to the user.
     */
    @Override
    protected void onStop() {
        super.onStop();
        mCustomTabsDelegate.unbindCustomTabsService(this);
        mKeyDelegate.detach(this);
    }

    /**
     * Called before the activity is destroyed.
     */
    @Override
    protected void onDestroy() {
        super.onDestroy();
        mDisposables.clear();
        mPreferenceObservable.unsubscribe(this);
        if (mTabLayoutMediator != null) {
            mTabLayoutMediator.detach();
            mTabLayoutMediator = null;
        }
        if (mPageChangeCallback != null) {
            mViewPager.unregisterOnPageChangeCallback(mPageChangeCallback);
            mPageChangeCallback = null;
        }
    }

    /**
     * Called when a key was pressed down and not handled by any of the views
     * inside of the activity.
     *
     * @param keyCode The value in {@link KeyEvent#getKeyCode()}.
     * @param event   Description of the key event.
     * @return If you handled the event, return true. If you want to allow the
     *         event to be handled by the next receiver, return false.
     */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        mKeyDelegate.setScrollable(getCurrent(Scrollable.class), mAppBar);
        mKeyDelegate.setBackInterceptor(getCurrent(KeyDelegate.BackInterceptor.class));
        return mKeyDelegate.onKeyDown(keyCode, event) ||
                super.onKeyDown(keyCode, event);
    }

    /**
     * Called when a key was released and not handled by any of the views
     * inside of the activity.
     *
     * @param keyCode The value in {@link KeyEvent#getKeyCode()}.
     * @param event   Description of the key event.
     * @return If you handled the event, return true. If you want to allow the
     *         event to be handled by the next receiver, return false.
     */
    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        return mKeyDelegate.onKeyUp(keyCode, event) ||
                super.onKeyUp(keyCode, event);
    }

    /**
     * Called when a long press has occurred and not handled by any of the views
     * inside of the activity.
     *
     * @param keyCode The value in {@link KeyEvent#getKeyCode()}.
     * @param event   Description of the key event.
     * @return If you handled the event, return true. If you want to allow the
     *         event to be handled by the next receiver, return false.
     */
    @Override
    public boolean onKeyLongPress(int keyCode, KeyEvent event) {
        return mKeyDelegate.onKeyLongPress(keyCode, event) ||
                super.onKeyLongPress(keyCode, event);
    }

    /**
     * Called when the current {@link Window} of the activity gains or loses
     * focus.
     *
     * @param hasFocus Whether the window now has focus.
     */
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        mSystemUiHelper.setFullscreen(hasFocus && mFullscreen);
    }

    /**
     * Called when the item has been changed.
     *
     * @param item The changed item.
     */
    @Override
    public void onItemChanged(@NonNull Item item) {
        mItem = item;
        if (mTabLayout.getTabCount() > 0) {
            // noinspection ConstantConditions
            mTabLayout.getTabAt(0).setText(getResources()
                    .getQuantityString(R.plurals.comments_count, item.getKidCount(), item.getKidCount()));
        }
    }

    /**
     * Toggles the fullscreen mode of the activity.
     */
    @Synthetic
    void setFullscreen() {
        mSystemUiHelper.setFullscreen(mFullscreen);
        mAppBar.setExpanded(!mFullscreen, true);
        mKeyDelegate.setAppBarEnabled(!mFullscreen);
        // Tabs switch pages; the pager must never take a drag away from the page content.
        mViewPager.setUserInputEnabled(false);

        AppUtils.toggleFab(mReplyButton, !mFullscreen);
        mBackPressedCallback.setEnabled(mFullscreen);
    }

    private void loadItem() {
        if (mItemLoadingProgress != null) {
            mItemLoadingProgress.setVisibility(View.VISIBLE);
        }
        if (mItemError != null) {
            mItemError.setVisibility(View.GONE);
        }
        if (mViewPager != null) {
            mViewPager.setVisibility(View.GONE);
        }
        if (TextUtils.isEmpty(mItemId) || mItemManager == null) {
            showItemError();
            return;
        }
        AppUtils.addDisposable(mDisposables, mItemManager.getItem(mItemId,
                getIntent().getIntExtra(EXTRA_CACHE_MODE, ItemManager.MODE_DEFAULT),
                new ItemResponseListener(this)));
    }

    private void showItemError() {
        if (mItemLoadingProgress != null) {
            mItemLoadingProgress.setVisibility(View.GONE);
        }
        if (mItemError != null) {
            mItemError.setVisibility(View.VISIBLE);
        }
        if (mViewPager != null) {
            mViewPager.setVisibility(View.GONE);
        }
        supportInvalidateOptionsMenu();
    }

    @Synthetic
    void onItemLoaded(@Nullable Item response) {
        if (response == null) {
            mItem = null;
            showItemError();
            return;
        }
        mItem = response;
        if (mItemLoadingProgress != null) {
            mItemLoadingProgress.setVisibility(View.GONE);
        }
        if (mItemError != null) {
            mItemError.setVisibility(View.GONE);
        }
        if (mViewPager != null) {
            mViewPager.setVisibility(View.VISIBLE);
        }
        supportInvalidateOptionsMenu();
        bindData(mItem);
    }

    /**
     * Binds determining favorite state and sets up the bookmark listener.
     */
    @Synthetic
    void bindFavorite() {
        if (mItem == null) {
            return;
        }
        if (!mItem.isStoryType()) {
            return;
        }
        mBookmark.setVisibility(View.VISIBLE);
        decorateFavorite(mItem.isFavorite());
        mBookmark.setOnClickListener(new View.OnClickListener() {
            private boolean mUndo;

            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                final int toastMessageResId;
                if (!mItem.isFavorite()) {
                    mFavoriteManager.add(ItemActivity.this, mItem);
                    toastMessageResId = R.string.toast_saved;
                } else {
                    mFavoriteManager.remove(ItemActivity.this, mItem.getId());
                    toastMessageResId = R.string.toast_removed;
                }
                if (!mUndo) {
                    AppUtils.showSnackbarWithUndo(mCoordinatorLayout, getSnackbarAnchor(), toastMessageResId, R.string.undo, () -> {
                        mUndo = true;
                        mBookmark.performClick();
                    });
                }
                mUndo = false;
            }
        });
    }

    @SuppressWarnings("ConstantConditions")
    private void bindData(@Nullable final WebItem story) {
        if (story == null) {
            if (BuildConfig.DEBUG) {
                android.util.Log.w("ItemActivity", "bindData: story is null");
            }
            return;
        }
        if (mAdapter != null) {
            return;
        }
        if (BuildConfig.DEBUG) {
            android.util.Log.d("ItemActivity", "bindData: " + story.getId() + " - " + story.getDisplayedTitle());
        }
        mCustomTabsDelegate.mayLaunchUrl(Uri.parse(story.getUrl()), null, null);
        bindFavorite();
        mSessionManager.view(story.getId());
        mVoteButton.setVisibility(View.VISIBLE);
        mVoteButton.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
            vote(story);
        });
        final TextView titleTextView = findViewById(android.R.id.text2);
        if (story.isStoryType()) {
            titleTextView.setText(story.getDisplayedTitle());
            setTaskTitle(story.getDisplayedTitle());
            if (!TextUtils.isEmpty(story.getSource())) {
                TextView sourceTextView = findViewById(R.id.source);
                sourceTextView.setText(story.getSource());
                sourceTextView.setVisibility(View.VISIBLE);
            }
        } else {
            AppUtils.setTextAppearance(titleTextView, R.style.TextAppearance_App_Small);
            titleTextView.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                    getResources().getDimension(AppUtils.getThemedResId(this, R.attr.contentTextSize)));
            CharSequence title = AppUtils.fromHtml(story.getDisplayedTitle(), true);
            titleTextView.setText(title);
            setTaskTitle(title);
        }

        final TextView postedTextView = findViewById(R.id.posted);
        postedTextView.setText(story.getDisplayedTime(this));
        postedTextView.append(story.getDisplayedAuthor(this, true, 0));
        postedTextView.setMovementMethod(LinkMovementMethod.getInstance());
        switch (story.getType()) {
            case Item.JOB_TYPE:
                postedTextView.setCompoundDrawablesWithIntrinsicBounds(
                        R.drawable.ic_work_white_18dp, 0, 0, 0);
                break;
            case Item.POLL_TYPE:
                postedTextView.setCompoundDrawablesWithIntrinsicBounds(
                        R.drawable.ic_poll_white_18dp, 0, 0, 0);
                break;
        }
        boolean hasText = story instanceof Item && !TextUtils.isEmpty(((Item) story).getText());
        mAdapter = new ItemPagerAdapter(this,
                new ItemPagerAdapter.Builder()
                        .setItem(story)
                        .setShowArticle(hasText || !mExternalBrowser)
                        .setCacheMode(getIntent().getIntExtra(EXTRA_CACHE_MODE, ItemManager.MODE_DEFAULT))

                        .setDefaultViewMode(mStoryViewMode));
        mViewPager.setAdapter(mAdapter);
        mViewPager.setOffscreenPageLimit(2);
        mTabLayoutMediator = new TabLayoutMediator(mTabLayout, mViewPager,
                (tab, position) -> tab.setText(mAdapter.getPageTitle(position)));
        mTabLayoutMediator.attach();
        mPageChangeCallback = new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                toggleFabs(position == 0, mNavButton, mReplyButton);
                Fragment fragment = getFragment(position);
                if (fragment instanceof WebFragment) {
                    // The page owns its scrolling, so nothing can expand the bar once it is
                    // collapsed; keep the tabs reachable while the web page is shown.
                    mAppBar.setExpanded(true, false);
                }
                if (fragment instanceof LazyLoadFragment) {
                    ((LazyLoadFragment) fragment).loadNow();
                }
                for (Fragment f : getSupportFragmentManager().getFragments()) {
                    if (f instanceof WebFragment) {
                        ((WebFragment) f).updateBackPressedCallback();
                    }
                }
            }
        };
        mViewPager.registerOnPageChangeCallback(mPageChangeCallback);
        mTabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                // handled by Mediator/ViewPager2 callback
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
                Fragment fragment = getFragment(mViewPager.getCurrentItem());
                if (fragment instanceof Scrollable) {
                    ((Scrollable) fragment).scrollToTop();
                }
                mAppBar.setExpanded(true, true);
            }
        });
        int defaultItem = Math.min(mAdapter.getItemCount() - 1,
                mStoryViewMode == Preferences.StoryViewMode.Comment ? 0 : 1);
        mViewPager.setCurrentItem(defaultItem, false);
        // Ensure initial state is updated (FABs, LazyLoad)
        if (mPageChangeCallback != null) {
            mPageChangeCallback.onPageSelected(defaultItem);
        } else {
            toggleFabs(defaultItem == 0, mNavButton, mReplyButton);
        }
        if (story.isStoryType() && mExternalBrowser && !hasText) {
            TextView buttonArticle = (TextView) findViewById(R.id.button_article);
            buttonArticle.setVisibility(View.VISIBLE);
            buttonArticle.setOnClickListener(v -> AppUtils.openWebUrlExternal(ItemActivity.this,
                    story, story.getUrl(), mCustomTabsDelegate.getSession()));
        }
        if (mFullscreen) {
            setFullscreen();
        }
    }

    private void decorateFavorite(boolean isFavorite) {
        mBookmark.setImageResource(
                isFavorite ? R.drawable.ic_bookmark_white_24dp : R.drawable.ic_bookmark_border_white_24dp);
    }

    @SuppressWarnings("unchecked")
    private <T> T getCurrent(Class<T> clazz) {
        if (mAdapter == null) {
            return null;
        }
        Fragment currentItem = getFragment(mViewPager.getCurrentItem());
        if (clazz.isInstance(currentItem)) {
            // noinspection unchecked
            return (T) currentItem;
        } else {
            return null;
        }
    }

    /**
     * Retrieves the fragment at the specified position.
     *
     * @param position The position of the fragment.
     * @return The fragment, or null.
     */
    private Fragment getFragment(int position) {
        return mAdapter != null ? mAdapter.findFragment(getSupportFragmentManager(), position) : null;
    }

    public boolean isCurrentPage(Fragment fragment) {
        if (mViewPager == null) {
            return false;
        }
        return getFragment(mViewPager.getCurrentItem()) == fragment;
    }

    @Synthetic
    void toggleFabs(boolean isComments,
            FloatingActionButton navigationFab,
            FloatingActionButton genericFab) {
        AppUtils.toggleFab(navigationFab, isComments &&
                Preferences.navigationEnabled(navigationFab.getContext()));
        AppUtils.toggleFab(genericFab, true);
        AppUtils.toggleFabAction(genericFab, mItem, isComments, v -> mFullscreenViewModel.setFullscreen(true));
    }

    private void vote(final WebItem story) {
        if (!mUserServices.voteUp(ItemActivity.this, story.getId(), new VoteCallback(this, story))) {
            AppUtils.showLogin(this, mAlertDialogBuilder);
        } else {
            if (story instanceof Item) {
                ((Item) story).incrementScore();
            }
        }
    }

    @Synthetic
    void onVoted(final WebItem story, Boolean successful) {
        View rootView = findViewById(android.R.id.content);
        View anchor = getSnackbarAnchor();
        if (successful == null) {
            if (rootView != null) {
                rootView.performHapticFeedback(HapticFeedbackConstants.REJECT);
            }
            AppUtils.showSnackbar(rootView, anchor, R.string.vote_failed, Snackbar.LENGTH_LONG);
        } else if (successful) {
            Drawable drawable = DrawableCompat.wrap(mVoteButton.getDrawable());
            DrawableCompat.setTint(drawable, ContextCompat.getColor(this, R.color.greenA700));
            AppUtils.showSnackbarWithUndo(rootView, anchor, R.string.voted, R.string.undo, () -> {
                mUserServices.unvote(ItemActivity.this, story.getId(), new UserServices.Callback() {});
                if (story instanceof Item) {
                    ((Item) story).decrementScore();
                }
                Drawable d = DrawableCompat.wrap(mVoteButton.getDrawable());
                DrawableCompat.setTintList(d, null);
                mVoteButton.setImageDrawable(mVoteButton.getDrawable());
            });
        } else {
            if (rootView != null) {
                rootView.performHapticFeedback(HapticFeedbackConstants.REJECT);
            }
            AppUtils.showLogin(this, mAlertDialogBuilder);
        }
    }

    @Nullable
    View getSnackbarAnchor() {
        View bottomNav = findViewById(R.id.bottom_nav);
        if (bottomNav != null && bottomNav.getVisibility() == View.VISIBLE) {
            return bottomNav;
        }
        View fab = findViewById(R.id.button_fab);
        if (fab != null && fab.getVisibility() == View.VISIBLE) {
            return fab;
        }
        if (mReplyButton != null && mReplyButton.getVisibility() == View.VISIBLE) {
            return mReplyButton;
        }
        if (mNavButton != null && mNavButton.getVisibility() == View.VISIBLE) {
            return mNavButton;
        }
        return null;
    }

    private void onPreferenceChanged(int key, boolean contextChanged) {
        if (!Preferences.navigationEnabled(this)) {
            NavFloatingActionButton.resetPosition(this);
        }
        AppUtils.toggleFab(mNavButton, navigationVisible());
    }

    private boolean navigationVisible() {
        return mViewPager.getCurrentItem() == 0 && Preferences.navigationEnabled(this);
    }

    static class ItemResponseListener implements ResponseListener<Item> {
        private final WeakReference<ItemActivity> mItemActivity;

        @Synthetic
        ItemResponseListener(ItemActivity itemActivity) {
            mItemActivity = new WeakReference<>(itemActivity);
        }

        @Override
        public void onResponse(@Nullable Item response) {
            if (mItemActivity.get() != null && !mItemActivity.get().isDestroyed()) {
                mItemActivity.get().onItemLoaded(response);
            }
        }

        @Override
        public void onError(String errorMessage) {
            ItemActivity activity = mItemActivity.get();
            if (activity != null && !activity.isDestroyed()) {
                activity.showItemError();
            }
        }
    }

    static class VoteCallback extends UserServices.Callback {
        private final WeakReference<ItemActivity> mItemActivity;
        private final WebItem mStory;

        @Synthetic
        VoteCallback(ItemActivity itemActivity, WebItem story) {
            mItemActivity = new WeakReference<>(itemActivity);
            mStory = story;
        }

        @Override
        public void onDone(boolean successful) {
            if (!successful && mStory instanceof Item) {
                ((Item) mStory).decrementScore();
            }
            if (mItemActivity.get() != null && !mItemActivity.get().isDestroyed()) {
                mItemActivity.get().onVoted(mStory, successful);
            }
        }

        @Override
        public void onError(Throwable throwable) {
            if (mStory instanceof Item) {
                ((Item) mStory).decrementScore();
            }
            if (mItemActivity.get() != null && !mItemActivity.get().isDestroyed()) {
                mItemActivity.get().onVoted(mStory, null);
            }
        }
    }
}
