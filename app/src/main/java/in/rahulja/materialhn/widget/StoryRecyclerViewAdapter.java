/*
 * Copyright (c) 2016 Ha Duy Trung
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

package in.rahulja.materialhn.widget;

import androidx.lifecycle.Observer;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.collection.ArrayMap;
import androidx.collection.ArraySet;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListUpdateCallback;
import androidx.recyclerview.widget.SortedList;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.SortedListAdapterCallback;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.HapticFeedbackConstants;
import android.widget.Toast;
import com.google.android.material.snackbar.Snackbar;

import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.inject.Inject;
import javax.inject.Named;

import static in.rahulja.materialhn.DataModule.HN;
import in.rahulja.materialhn.ActivityModule;
import in.rahulja.materialhn.AppUtils;
import in.rahulja.materialhn.BuildConfig;
import in.rahulja.materialhn.ComposeActivity;
import in.rahulja.materialhn.MaterialisticApplication;
import in.rahulja.materialhn.Preferences;
import in.rahulja.materialhn.R;
import in.rahulja.materialhn.UserActivity;
import in.rahulja.materialhn.accounts.UserServices;
import in.rahulja.materialhn.annotation.Synthetic;
import in.rahulja.materialhn.data.FavoriteManager;
import in.rahulja.materialhn.data.Item;
import in.rahulja.materialhn.data.ItemManager;
import io.reactivex.rxjava3.disposables.CompositeDisposable;
import io.reactivex.rxjava3.disposables.Disposable;
import in.rahulja.materialhn.data.MaterialisticDatabase;
import in.rahulja.materialhn.data.ResponseListener;
import in.rahulja.materialhn.data.SessionManager;

import static androidx.recyclerview.widget.RecyclerView.NO_POSITION;
import static in.rahulja.materialhn.Preferences.SwipeAction.Save;

public class StoryRecyclerViewAdapter extends
        ListRecyclerViewAdapter<ListRecyclerViewAdapter.ItemViewHolder, Item> {
    private static final String STATE_SHOW_ALL = "state:showAll";
    private static final String STATE_USERNAME = "state:username";
    private static final int VIEW_TYPE_SKELETON = 2;
    public static final int SKELETON_COUNT = 6;
    private boolean mLoading;

    @SuppressLint("NotifyDataSetChanged")
    public void setLoading(boolean loading) {
        if (mLoading != loading) {
            mLoading = loading;
            notifyDataSetChanged();
        }
    }

    public boolean isLoading() {
        return mLoading;
    }

    @Synthetic
    static int getViewTypeSkeleton() {
        return VIEW_TYPE_SKELETON;
    }

    private final Object VOTED = new Object();
    private final RecyclerView.OnScrollListener mAutoViewScrollListener = new RecyclerView.OnScrollListener() {
        @Override
        public void onScrolled(RecyclerView recyclerView, int dx, int dy) {
            if (dy > 0) { // scrolling
                          // down
                markAsViewed(
                        ((LinearLayoutManager) recyclerView.getLayoutManager()).findFirstVisibleItemPosition() - 1);
            }
        }
    };
    private final Preferences.Observable mPrefObservable = new Preferences.Observable();
    private final SortedList.Callback<Item> mSortedListCallback = new SortedListAdapterCallback<Item>(this) {
        @Override
        public int compare(Item o1, Item o2) {
            return o1.getRank() - o2.getRank();
        }

        @Override
        public boolean areContentsTheSame(Item item1, Item item2) {
            return areItemsTheSame(item1, item2) && item1.getLocalRevision() == item2.getLocalRevision();
        }

        @Override
        public boolean areItemsTheSame(Item item1, Item item2) {
            return item1.getLongId() == item2.getLongId();
        }
    };
    @Inject
    @Named(HN)
    ItemManager mItemManager;
    private final CompositeDisposable mDisposables = new CompositeDisposable();
    @Inject
    SessionManager mSessionManager;
    @Synthetic
    final SortedList<Item> mItems = new SortedList<>(Item.class, mSortedListCallback);
    @Synthetic
    final ArraySet<Item> mAdded = new ArraySet<>();
    @Synthetic
    final ArrayMap<String, Integer> mPromoted = new ArrayMap<>();
    private final java.util.Map<String, Item> mItemMap = new java.util.HashMap<>();
    @Synthetic
    final Set<String> mPendingIds = new HashSet<>();
    @Synthetic
    int mDetailRequestsInFlight;
    @Synthetic
    int mItemsGeneration;
    @Synthetic
    boolean mDetailErrorPending;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private View mAnchorView;

    public void setAnchorView(@Nullable View anchorView) {
        mAnchorView = anchorView;
    }

    @Nullable
    View getSnackbarAnchor() {
        if (mAnchorView != null) {
            return mAnchorView.getVisibility() == View.VISIBLE ? mAnchorView : null;
        }
        if (mRecyclerView != null) {
            View root = mRecyclerView.getRootView();
            if (root != null) {
                View bottomNav = root.findViewById(R.id.bottom_nav);
                if (bottomNav != null && bottomNav.getVisibility() == View.VISIBLE) {
                    return bottomNav;
                }
                View fab = root.findViewById(R.id.button_fab);
                if (fab != null && fab.getVisibility() == View.VISIBLE) {
                    return fab;
                }
                View replyButton = root.findViewById(R.id.reply_button);
                if (replyButton != null && replyButton.getVisibility() == View.VISIBLE) {
                    return replyButton;
                }
                View navButton = root.findViewById(R.id.navigation_button);
                if (navButton != null && navButton.getVisibility() == View.VISIBLE) {
                    return navButton;
                }
            }
        }
        return null;
    }

    private final Runnable mLoadRunnable = new Runnable() {
        @Override
        public void run() {
            if (mPendingIds.isEmpty()) {
                return;
            }
            String[] ids = mPendingIds.toArray(new String[0]);
            mPendingIds.clear();
            ItemsResponseListener listener = new ItemsResponseListener(StoryRecyclerViewAdapter.this, ids);
            mDetailRequestsInFlight++;
            Disposable disposable = mItemManager.getItems(ids, getItemCacheMode(), listener);
            listener.mDisposable = disposable;
            AppUtils.addDisposable(mDisposables, disposable);
        }
    };
    @Synthetic
    int mFavoriteRevision = 1;
    private String mUsername;
    private boolean mHighlightUpdated = true;
    private boolean mShowAll = true;
    private int mCacheMode = ItemManager.MODE_DEFAULT;
    private ItemTouchHelper mItemTouchHelper;
    @Synthetic
    ItemTouchHelperCallback mCallback;

    @SuppressLint("NotifyDataSetChanged")
    private final Observer<Uri> mObserver = uri -> {
        if (uri == null) {
            return;
        }
        if (FavoriteManager.Companion.isCleared(uri)) {
            mFavoriteRevision++; // invalidate all favorite statuses
            notifyDataSetChanged();
            return;
        }
        int position = NO_POSITION;
        for (int i = 0; i < mItems.size(); i++) {
            if (TextUtils.equals(mItems.get(i).getId(), uri.getLastPathSegment())) {
                position = i;
                break;
            }
        }
        if (position == NO_POSITION) {
            return;
        }
        Item item = mItems.get(position);
        if (FavoriteManager.Companion.isAdded(uri)) {
            item.setFavorite(true);
            item.setLocalRevision(mFavoriteRevision);
        } else if (FavoriteManager.Companion.isRemoved(uri)) {
            item.setFavorite(false);
            item.setLocalRevision(mFavoriteRevision);
        } else {
            item.setIsViewed(true);
        }
        notifyItemChanged(position);
    };
    private UpdateListener mUpdateListener;

    public interface UpdateListener {
        void onUpdated(boolean showAll, int itemCount, View.OnClickListener actionClickListener);

        void onLoadError();
    }

    public StoryRecyclerViewAdapter(Context context) {
        super(context);
        ((MaterialisticApplication) context.getApplicationContext()).applicationComponent.inject(this);
        mCallback = new ItemTouchHelperCallback(context,
                Preferences.getListSwipePreferences(context)) {
            @Override
            public int getSwipeDirs(RecyclerView recyclerView, RecyclerView.ViewHolder viewHolder) {
                if (super.getSwipeDirs(recyclerView, viewHolder) == 0) {
                    return 0;
                }
                int position = viewHolder.getBindingAdapterPosition();
                if (position == NO_POSITION) {
                    return 0;
                }
                Item item = getItem(position);
                if (item == null) {
                    return 0;
                }
                mSaved = item.isFavorite();
                return checkSwipeDir(0, ItemTouchHelper.LEFT, mCallback.getLeftSwipeAction(), item) |
                        checkSwipeDir(0, ItemTouchHelper.RIGHT, mCallback.getRightSwipeAction(), item);
            }

            @Override
            public void onSwiped(RecyclerView.ViewHolder viewHolder, int direction) {
                viewHolder.itemView.performHapticFeedback(HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE);
                Preferences.SwipeAction action = direction == ItemTouchHelper.LEFT ? getLeftSwipeAction()
                        : getRightSwipeAction();
                int position = viewHolder.getBindingAdapterPosition();
                if (position == NO_POSITION) {
                    return;
                }
                Item item = getItem(position);
                if (item == null) {
                    return;
                }
                switch (action) {
                    case Save:
                        toggleSave(item);
                        break;
                    case Refresh:
                        refresh(item, viewHolder);
                        break;
                    case Vote:
                        int votePosition = viewHolder.getBindingAdapterPosition();
                        if (votePosition == NO_POSITION) {
                            return;
                        }
                        notifyItemChanged(votePosition);
                        vote(item, viewHolder);
                        break;
                    case Share:
                        notifyItemChanged(viewHolder.getBindingAdapterPosition());
                        AppUtils.share(mContext, item.getDisplayedTitle(), item.getUrl());
                        break;
                }
            }

            private int checkSwipeDir(int swipeDirs, int swipeDir, Preferences.SwipeAction action, Item item) {
                switch (action) {
                    case None:
                        break;
                    case Vote:
                        if (!item.isVoted() && !item.isPendingVoted()) {
                            swipeDirs |= swipeDir;
                        }
                        break;
                    default:
                        swipeDirs |= swipeDir;
                        break;
                }
                return swipeDirs;
            }

        };
        mItemTouchHelper = new ItemTouchHelper(mCallback);
    }

    private RecyclerView.OnItemTouchListener mTouchListener;

    @SuppressLint("NotifyDataSetChanged")
    @Override
    public void onAttachedToRecyclerView(RecyclerView recyclerView) {
        super.onAttachedToRecyclerView(recyclerView);
        MaterialisticDatabase.getInstance(recyclerView.getContext()).getLiveData().observeForever(mObserver);
        mItemTouchHelper.attachToRecyclerView(recyclerView);
        if (mTouchListener == null) {
            mTouchListener = new RecyclerView.SimpleOnItemTouchListener() {
                @Override
                public boolean onInterceptTouchEvent(RecyclerView rv, android.view.MotionEvent e) {
                    if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                        mCallback.recordTouchDown(e.getX());
                    }
                    return false;
                }
            };
        }
        recyclerView.addOnItemTouchListener(mTouchListener);
        toggleAutoMarkAsViewed(recyclerView);
        mPrefObservable.subscribe(recyclerView.getContext(),
                (key, contextChanged) -> {
                    mCallback.setSwipePreferences(recyclerView.getContext(),
                            Preferences.getListSwipePreferences(recyclerView.getContext()));
                    notifyDataSetChanged();
                },
                R.string.pref_list_swipe_left,
                R.string.pref_list_swipe_right);
    }

    @Override
    public void onDetachedFromRecyclerView(RecyclerView recyclerView) {
        super.onDetachedFromRecyclerView(recyclerView);
        mDisposables.clear();
        MaterialisticDatabase.getInstance(recyclerView.getContext()).getLiveData().removeObserver(mObserver);
        if (mTouchListener != null) {
            recyclerView.removeOnItemTouchListener(mTouchListener);
        }
        mItemTouchHelper.attachToRecyclerView(null);
        mPrefObservable.unsubscribe(recyclerView.getContext());
    }

    @Override
    public ItemViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        if (viewType == VIEW_TYPE_SKELETON) {
            ItemViewHolder holder = new SkeletonViewHolder(
                    mInflater.inflate(R.layout.item_story_skeleton, parent, false));
            if (!isCardViewEnabled()) {
                holder.flatten();
            }
            return holder;
        }
        return super.onCreateViewHolder(parent, viewType);
    }

    @Override
    protected ItemViewHolder create(ViewGroup parent, int viewType) {
        return new ItemViewHolder(mInflater.inflate(R.layout.item_story, parent, false));
    }

    @Override
    public void onBindViewHolder(ItemViewHolder holder, int position) {
        if (holder instanceof SkeletonViewHolder) {
            ((SkeletonViewHolder) holder).start();
            Item item = getItem(position);
            if (item != null && !isItemAvailable(item)) {
                int adapterPosition = holder.getBindingAdapterPosition();
                if (adapterPosition != RecyclerView.NO_POSITION) {
                    loadItem(adapterPosition);
                }
            }
            return;
        }
        super.onBindViewHolder(holder, position);
    }

    @Override
    public void onBindViewHolder(ItemViewHolder holder, int position, List<Object> payloads) {
        if (holder instanceof SkeletonViewHolder) {
            onBindViewHolder(holder, position);
            return;
        }
        if (payloads.contains(VOTED)) {
            holder.animateVote(getItem(position).getScore());
        } else {
            super.onBindViewHolder(holder, position, payloads);
        }
    }

    @Override
    public void onViewAttachedToWindow(ItemViewHolder holder) {
        super.onViewAttachedToWindow(holder);
        if (holder instanceof SkeletonViewHolder) {
            ((SkeletonViewHolder) holder).start();
        }
    }

    @Override
    public void onViewDetachedFromWindow(ItemViewHolder holder) {
        super.onViewDetachedFromWindow(holder);
        if (holder instanceof SkeletonViewHolder) {
            ((SkeletonViewHolder) holder).stop();
        }
    }

    @Override
    public void onViewRecycled(ItemViewHolder holder) {
        super.onViewRecycled(holder);
        if (holder instanceof SkeletonViewHolder) {
            ((SkeletonViewHolder) holder).stop();
        }
    }

    @Override
    public int getItemCount() {
        if (mLoading && (mItems == null || mItems.size() == 0)) {
            return SKELETON_COUNT;
        }
        if (mShowAll) {
            return mItems.size();
        } else {
            return mAdded.size();
        }
    }

    @Override
    public int getItemViewType(int position) {
        if (mLoading && (mItems == null || mItems.size() == 0)) {
            return VIEW_TYPE_SKELETON;
        }
        Item item = getItem(position);
        if (!isItemAvailable(item)) {
            return VIEW_TYPE_SKELETON;
        }
        return super.getItemViewType(position);
    }

    @Override
    public Bundle saveState() {
        Bundle savedState = super.saveState();
        savedState.putBoolean(STATE_SHOW_ALL, mShowAll);
        savedState.putString(STATE_USERNAME, mUsername);
        return savedState;
    }

    @Override
    public void restoreState(Bundle savedState) {
        if (savedState == null) {
            return;
        }
        super.restoreState(savedState);
        mShowAll = savedState.getBoolean(STATE_SHOW_ALL, true);
        mUsername = savedState.getString(STATE_USERNAME);
    }

    public void setUpdateListener(UpdateListener updateListener) {
        mUpdateListener = updateListener;
    }

    @Synthetic
    int getPosition(Item item) {
        return mItems.indexOf(item);
    }

    public SortedList<Item> getItems() {
        return mItems;
    }

    public void setItems(Item[] items) {
        mItemsGeneration++;
        mLoading = false;
        if (BuildConfig.DEBUG) {
            android.util.Log.d("StoryRecyclerViewAdapter", "setItems: count=" + (items != null ? items.length : 0));
        }
        setUpdated(items);
        mItems.clear();
        mItems.addAll(items);
        mItemMap.clear();
        if (items != null) {
            for (Item item : items) {
                mItemMap.put(item.getId(), item);
            }
        }
    }

    public void setHighlightUpdated(boolean highlightUpdated) {
        mHighlightUpdated = highlightUpdated;
    }

    public void setShowAll(boolean showAll) {
        mShowAll = showAll;
    }

    @SuppressLint("NotifyDataSetChanged")
    public void initDisplayOptions(RecyclerView recyclerView) {
        mHighlightUpdated = Preferences.highlightUpdatedEnabled(recyclerView.getContext());
        mUsername = Preferences.getUsername(recyclerView.getContext());
        if (isAttached()) {
            toggleAutoMarkAsViewed(recyclerView);
            notifyDataSetChanged();
        }
    }

    public void toggleSave(String itemId) {
        int position = NO_POSITION;
        for (int i = 0; i < mItems.size(); i++) {
            if (TextUtils.equals(mItems.get(i).getId(), itemId)) {
                position = i;
                break;
            }
        }
        if (position == NO_POSITION) {
            return;
        }
        toggleSave(mItems.get(position));
    }

    @Override
    protected void loadItem(final int adapterPosition) {
        Item item = getItem(adapterPosition);
        if (item.getLocalRevision() == 0) {
            return;
        }
        item.setLocalRevision(0);
        mPendingIds.add(item.getId());
        mHandler.removeCallbacks(mLoadRunnable);
        mHandler.post(mLoadRunnable);
    }

    @Override
    protected void bindItem(final ItemViewHolder holder, int position) {
        final Item story = getItem(position);
        if (mHighlightUpdated) {
            holder.setUpdated(story,
                    mAdded.contains(story),
                    mPromoted.containsKey(story.getId()) ? mPromoted.get(story.getId()) : 0);
        }
        holder.setChecked(isSelected(story.getId()) ||
                !TextUtils.isEmpty(mUsername) && TextUtils.equals(mUsername, story.getBy()));
        holder.setViewed(story.isViewed());
        if (story.getLocalRevision() < mFavoriteRevision) {
            story.setFavorite(false);
        }
        holder.setFavorite(story.isFavorite());
        holder.bindMoreOptions(anchor -> showMoreOptions(anchor, story, holder), true);
    }

    @Override
    protected boolean isItemAvailable(Item item) {
        return item != null && item.getLocalRevision() > 0;
    }

    @Override
    protected Item getItem(int position) {
        if (position < 0 || position >= getItems().size()) {
            return null;
        }
        return getItems().get(position);
    }

    @Override
    protected int getItemCacheMode() {
        return mCacheMode;
    }

    private void setUpdated(Item[] items) {
        if (!mHighlightUpdated || getItems() == null) {
            return;
        }
        if (mItems.size() == 0) {
            return;
        }
        mAdded.clear();
        mPromoted.clear();
        DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return mItems.size();
            }

            @Override
            public int getNewListSize() {
                return items.length;
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                return mItems.get(oldItemPosition).getLongId() == items[newItemPosition].getLongId();
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                return areItemsTheSame(oldItemPosition, newItemPosition);
            }
        }).dispatchUpdatesTo(new ListUpdateCallback() {
            @Override
            public void onInserted(int position, int count) {
                mAdded.add(items[position]);
                notifyUpdated();
            }

            @Override
            public void onRemoved(int position, int count) {
                // no-op
            }

            @Override
            public void onMoved(int fromPosition, int toPosition) {
                if (toPosition < fromPosition) {
                    mPromoted.put(mItems.get(fromPosition).getId(), fromPosition - toPosition);
                }
            }

            @Override
            public void onChanged(int position, int count, Object payload) {
                // no-op
            }
        });
    }

    @SuppressLint("NotifyDataSetChanged")
    @Synthetic
    void notifyUpdated() {
        if (mUpdateListener != null) {
            mUpdateListener.onUpdated(mShowAll, mAdded.size(), v -> {
                setShowAll(!mShowAll);
                notifyUpdated();
                notifyDataSetChanged();
            });
        }
    }

    @Synthetic
    void onItemLoaded(Item item) {
        int position = getItems().indexOf(item);
        if (BuildConfig.DEBUG) {
            android.util.Log.d("StoryRecyclerViewAdapter", "onItemLoaded: " + item.getId() + " at position " + position);
        }
        // ignore changes if item was invalidated by refresh / filter
        if (position >= 0 && position < getItemCount()) {
            notifyItemChanged(position);
        }
    }

    @Synthetic
    void updateItem(Item loaded) {
        Item existing = mItemMap.get(loaded.getId());
        if (existing != null) {
            existing.populate(loaded);
            onItemLoaded(existing);
        }
    }

    @Synthetic
    void updateItems(Item[] loadedItems) {
        boolean changed = false;
        for (Item loaded : loadedItems) {
            Item existing = mItemMap.get(loaded.getId());
            if (existing != null) {
                existing.populate(loaded);
                changed = true;
                if (BuildConfig.DEBUG) {
                    android.util.Log.d("StoryRecyclerViewAdapter", "onItemLoaded: " + existing.getId() + " at position " + getItems().indexOf(existing));
                }
            }
        }
        if (changed) {
            // Re-evaluating items is required to reflect populated changes efficiently.
            // If we use notifyDataSetChanged(), structural changes or complete rebinds
            // would be required. However, for Item array specifically, calculating DiffUtil
            // works best or doing a notifyItemRangeChanged(). Here we can notify all visible
            // or just trigger notifyItemRangeChanged(0, getItemCount()) to avoid structural resets.
            notifyItemRangeChanged(0, getItemCount());
        }
    }

    @Synthetic
    void onItemLoadFailed(Item item) {
        if (item == null) {
            return;
        }
        if (!TextUtils.isEmpty(item.getDisplayedTitle())) {
            item.setLocalRevision(mFavoriteRevision);
            int index = getItems().indexOf(item);
            if (index >= 0) {
                notifyItemChanged(index);
            }
            reportDetailErrorIfTerminal(1);
        } else {
            removeFailedItem(item.getId());
            reportDetailErrorIfTerminal(1);
        }
    }

    private void removeFailedItem(String id) {
        Item e = mItemMap.remove(id);
        if (e != null) {
            int p = getItems().indexOf(e);
            if (p >= 0) {
                mItems.removeItemAt(p);
            }
        }
    }

    private boolean hasLoadedRow() {
        for (int i = 0; i < mItems.size(); i++) {
            if (isItemAvailable(mItems.get(i))) {
                return true;
            }
        }
        return false;
    }

    private boolean isDetailTerminal() {
        return mDetailRequestsInFlight == 0 && mPendingIds.isEmpty();
    }

    @Synthetic
    void reportDetailErrorIfTerminal(int failedCount) {
        if (failedCount > 0) {
            if (hasLoadedRow() || isDetailTerminal()) {
                mDetailErrorPending = false;
                if (mUpdateListener != null) {
                    mUpdateListener.onLoadError();
                }
            } else {
                mDetailErrorPending = true;
            }
            return;
        }
        if (mDetailErrorPending && (hasLoadedRow() || isDetailTerminal())) {
            mDetailErrorPending = false;
            if (mUpdateListener != null) {
                mUpdateListener.onLoadError();
            }
        }
    }

    @Synthetic
    void showMoreOptions(View v, final Item story, final ItemViewHolder holder) {
        mPopupMenu.create(mContext, v, Gravity.NO_GRAVITY)
                .inflate(R.menu.menu_contextual_story)
                .setMenuItemTitle(R.id.menu_contextual_save,
                        story.isFavorite() ? R.string.unsave : R.string.save)
                .setMenuItemVisible(R.id.menu_contextual_save,
                        !mCallback.hasAction(Preferences.SwipeAction.Save))
                .setMenuItemVisible(R.id.menu_contextual_vote,
                        !mCallback.hasAction(Preferences.SwipeAction.Vote))
                .setMenuItemVisible(R.id.menu_contextual_refresh,
                        !mCallback.hasAction(Preferences.SwipeAction.Refresh))
                .setOnMenuItemClickListener(item -> {
                    if (item.getItemId() == R.id.menu_contextual_save) {
                        toggleSave(story);
                        return true;
                    }
                    if (item.getItemId() == R.id.menu_contextual_vote) {
                        holder.itemView.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
                        vote(story, holder);
                        return true;
                    }
                    if (item.getItemId() == R.id.menu_contextual_refresh) {
                        refresh(story, holder);
                        return true;
                    }
                    if (item.getItemId() == R.id.menu_contextual_comment) {
                        mContext.startActivity(new Intent(mContext, ComposeActivity.class)
                                .putExtra(ComposeActivity.EXTRA_PARENT_ID, story.getId())
                                .putExtra(ComposeActivity.EXTRA_PARENT_TEXT,
                                        story.getDisplayedTitle()));
                        return true;
                    }
                    if (item.getItemId() == R.id.menu_contextual_profile) {
                        mContext.startActivity(new Intent(mContext, UserActivity.class)
                                .putExtra(UserActivity.EXTRA_USERNAME, story.getBy()));
                        return true;
                    }
                    if (item.getItemId() == R.id.menu_contextual_share) {
                        AppUtils.share(mContext, story.getDisplayedTitle(), story.getUrl());
                        return true;
                    }
                    return false;
                })
                .show();
    }

    @Synthetic
    void toggleSave(final Item story) {
        if (mRecyclerView == null) {
            return;
        }
        mRecyclerView.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
        boolean wasFavorite = story.isFavorite();
        View anchor = getSnackbarAnchor();
        if (!wasFavorite) {
            mFavoriteManager.add(mContext, story);
            AppUtils.showSnackbarWithUndo(mRecyclerView, anchor, R.string.toast_saved, R.string.undo, () -> {
                mFavoriteManager.remove(mContext, story.getId());
            });
        } else {
            mFavoriteManager.remove(mContext, story.getId());
            AppUtils.showSnackbarWithUndo(mRecyclerView, anchor, R.string.toast_removed, R.string.undo, () -> {
                mFavoriteManager.add(mContext, story);
            });
        }
    }

    @Synthetic
    void refresh(Item story, RecyclerView.ViewHolder holder) {
        int position = holder.getBindingAdapterPosition();
        if (position == NO_POSITION) {
            return;
        }
        story.setLocalRevision(-1);
        notifyItemChanged(position);
    }

    @Synthetic
    void vote(final Item story, final RecyclerView.ViewHolder holder) {
        int position = holder.getBindingAdapterPosition();
        if (!mUserServices.voteUp(mContext, story.getId(),
                new VoteCallback(this, story))) {
            AppUtils.showLogin(mContext, mAlertDialogBuilder);
        } else {
            story.incrementScore();
            if (position != NO_POSITION) {
                notifyItemChanged(position, VOTED);
            }
        }
    }

    @Synthetic
    void onVoted(final VoteAction voteAction, Boolean successful) {
        if (mRecyclerView == null) {
            return;
        }
        View anchor = getSnackbarAnchor();
        if (successful == null || !successful) {
            mRecyclerView.performHapticFeedback(HapticFeedbackConstants.REJECT);
            AppUtils.showSnackbar(mRecyclerView, anchor, R.string.vote_failed, Snackbar.LENGTH_LONG);
            if (voteAction != null) {
                int currentPos = getPosition(voteAction.item);
                if (currentPos != NO_POSITION && currentPos < getItemCount()) {
                    notifyItemChanged(currentPos);
                }
            }
        } else {
            AppUtils.showSnackbarWithUndo(mRecyclerView, anchor, R.string.voted, R.string.undo, () -> {
                mUserServices.unvote(mContext, voteAction.itemId, new UserServices.Callback() {});
                voteAction.item.decrementScore();
                int currentPos = getPosition(voteAction.item);
                if (currentPos != NO_POSITION && currentPos < getItemCount()) {
                    notifyItemChanged(currentPos, VOTED);
                }
            });
        }
    }

    public void setCacheMode(int cacheMode) {
        mCacheMode = cacheMode;
    }

    @Synthetic
    void markAsViewed(int position) {
        if (position < 0) {
            return;
        }
        Item item = mItems != null && position < mItems.size() ? mItems.get(position) : null;
        if (item == null || !isItemAvailable(item) || item.isViewed()) {
            return;
        }
        mSessionManager.view(item.getId());
    }

    private void toggleAutoMarkAsViewed(RecyclerView recyclerView) {
        if (Preferences.autoMarkAsViewed(recyclerView.getContext())) {
            recyclerView.addOnScrollListener(mAutoViewScrollListener);
        } else {
            recyclerView.removeOnScrollListener(mAutoViewScrollListener);
        }
    }

    static class ItemResponseListener implements ResponseListener<Item> {
        private final WeakReference<StoryRecyclerViewAdapter> mAdapter;
        private final Item mPartialItem;

        @Synthetic
        ItemResponseListener(StoryRecyclerViewAdapter adapter,
                Item partialItem) {
            mAdapter = new WeakReference<>(adapter);
            mPartialItem = partialItem;
        }

        @Override
        public void onResponse(@Nullable Item response) {
            StoryRecyclerViewAdapter adapter = mAdapter.get();
            if (adapter != null && adapter.isAttached()) {
                if (response != null) {
                    mPartialItem.populate(response);
                    adapter.onItemLoaded(mPartialItem);
                } else {
                    adapter.onItemLoadFailed(mPartialItem);
                }
            }
        }

        @Override
        public void onError(String errorMessage) {
            StoryRecyclerViewAdapter adapter = mAdapter.get();
            if (adapter != null && adapter.isAttached()) {
                adapter.onItemLoadFailed(mPartialItem);
            }
        }
    }

    static class ItemsResponseListener implements ResponseListener<Item[]> {
        private final WeakReference<StoryRecyclerViewAdapter> mAdapter;
        private final String[] mRequestedIds;
        private final int mGeneration;
        @Nullable
        Disposable mDisposable;
        private boolean mTerminated;

        ItemsResponseListener(StoryRecyclerViewAdapter adapter, String[] requestedIds) {
            mAdapter = new WeakReference<>(adapter);
            mRequestedIds = requestedIds != null ? requestedIds : new String[0];
            mGeneration = adapter.mItemsGeneration;
        }

        private void onTerminal() {
            if (mTerminated) {
                return;
            }
            mTerminated = true;
            StoryRecyclerViewAdapter adapter = mAdapter.get();
            Disposable disposable = mDisposable;
            mDisposable = null;
            if (disposable != null && adapter != null) {
                adapter.mDisposables.remove(disposable);
            }
            if (adapter != null && adapter.mDetailRequestsInFlight > 0) {
                adapter.mDetailRequestsInFlight--;
            }
        }

        @Override
        public void onResponse(Item[] items) {
            if (mTerminated) {
                return;
            }
            onTerminal();
            StoryRecyclerViewAdapter adapter = mAdapter.get();
            if (adapter == null || mGeneration != adapter.mItemsGeneration) {
                return;
            }
            if (items != null && adapter.isAttached()) {
                adapter.updateItems(items);
            }
            Set<String> returnedIds = new HashSet<>();
            if (items != null) {
                for (Item item : items) {
                    if (item != null) {
                        returnedIds.add(item.getId());
                    }
                }
            }
            int failedCount = 0;
            for (String id : mRequestedIds) {
                if (!returnedIds.contains(id)) {
                    failedCount++;
                    adapter.removeFailedItem(id);
                }
            }
            adapter.reportDetailErrorIfTerminal(failedCount);
        }

        @Override
        public void onError(String error) {
            if (mTerminated) {
                return;
            }
            onTerminal();
            StoryRecyclerViewAdapter adapter = mAdapter.get();
            if (adapter == null || mGeneration != adapter.mItemsGeneration) {
                return;
            }
            int failedCount = 0;
            for (String id : mRequestedIds) {
                failedCount++;
                adapter.removeFailedItem(id);
            }
            adapter.reportDetailErrorIfTerminal(failedCount);
        }
    }

    static class VoteAction {
        final String itemId;
        final Item item;
        final int position;

        VoteAction(String itemId, Item item, int position) {
            this.itemId = itemId;
            this.item = item;
            this.position = position;
        }
    }

    static class VoteCallback extends UserServices.Callback {
        private final WeakReference<StoryRecyclerViewAdapter> mAdapter;
        private final Item mItem;

        @Synthetic
        VoteCallback(StoryRecyclerViewAdapter adapter, Item item) {
            mAdapter = new WeakReference<>(adapter);
            mItem = item;
        }

        @Override
        public void onDone(boolean successful) {
            mItem.clearPendingVoted();
            if (!successful) {
                mItem.decrementScore();
            }
            StoryRecyclerViewAdapter adapter = mAdapter.get();
            if (adapter != null && adapter.isAttached()) {
                int position = adapter.getPosition(mItem);
                adapter.onVoted(new VoteAction(mItem.getId(), mItem, position), successful);
            }
        }

        @Override
        public void onError(Throwable throwable) {
            mItem.clearPendingVoted();
            mItem.decrementScore();
            StoryRecyclerViewAdapter adapter = mAdapter.get();
            if (adapter != null && adapter.isAttached()) {
                int position = adapter.getPosition(mItem);
                adapter.onVoted(new VoteAction(mItem.getId(), mItem, position), null);
            }
        }
    }

    static abstract class ItemTouchHelperCallback extends PeekabooTouchHelperCallback {
        private final String mSaveText;
        private final String mUnsaveText;
        boolean mSaved;
        private Preferences.SwipeAction[] mSwipePreferences;
        private String[] mTexts = new String[2];
        private int[] mColors = new int[2];

        ItemTouchHelperCallback(Context context, Preferences.SwipeAction[] swipePreferences) {
            super(context);
            mSaveText = context.getString(R.string.save);
            mUnsaveText = context.getString(R.string.unsave);
            setSwipePreferences(context, swipePreferences);
        }

        @Override
        protected String getLeftText() {
            return getLeftSwipeAction() == Save ? getSaveText() : mTexts[0];
        }

        @Override
        protected String getRightText() {
            return getRightSwipeAction() == Save ? getSaveText() : mTexts[1];
        }

        @Override
        protected int getLeftTextColor() {
            return mColors[0];
        }

        @Override
        protected int getRightTextColor() {
            return mColors[1];
        }

        @Synthetic
        void setSwipePreferences(Context context, Preferences.SwipeAction[] swipePreferences) {
            mSwipePreferences = swipePreferences;
            for (int i = 0; i < 2; i++) {
                switch (swipePreferences[i]) {
                    case Vote:
                        mTexts[i] = context.getString(R.string.vote_up);
                        mColors[i] = ContextCompat.getColor(context, R.color.greenA700);
                        break;
                    case Save:
                        mTexts[i] = null; // dynamic text
                        mColors[i] = ContextCompat.getColor(context, R.color.orange500);
                        break;
                    case Refresh:
                        mTexts[i] = context.getString(R.string.refresh);
                        mColors[i] = ContextCompat.getColor(context, R.color.lightBlueA700);
                        break;
                    case Share:
                        mTexts[i] = context.getString(R.string.share);
                        mColors[i] = ContextCompat.getColor(context, R.color.lightBlueA700);
                        break;
                    default:
                        mTexts[i] = null;
                        mColors[i] = 0;
                        break;
                }
            }
        }

        Preferences.SwipeAction getLeftSwipeAction() {
            return mSwipePreferences == null ? Preferences.SwipeAction.None : mSwipePreferences[0];
        }

        Preferences.SwipeAction getRightSwipeAction() {
            return mSwipePreferences == null ? Preferences.SwipeAction.None : mSwipePreferences[1];
        }

        boolean hasAction(Preferences.SwipeAction action) {
            return mSwipePreferences != null &&
                    (mSwipePreferences[0] == action || mSwipePreferences[1] == action);
        }

        private String getSaveText() {
            return mSaved ? mUnsaveText : mSaveText;
        }
    }

    public static class SkeletonViewHolder extends ItemViewHolder {
        private ValueAnimator mAnimator;

        public SkeletonViewHolder(View itemView) {
            super(itemView);
            itemView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View v) {
                    start();
                }

                @Override
                public void onViewDetachedFromWindow(View v) {
                    stop();
                }
            });
        }

        @Override
        public void clear() {
            stop();
            super.clear();
        }

        public void start() {
            if (mAnimator == null) {
                mAnimator = ValueAnimator.ofFloat(0.4f, 0.8f);
                mAnimator.setDuration(900);
                mAnimator.setRepeatMode(ValueAnimator.REVERSE);
                mAnimator.setRepeatCount(ValueAnimator.INFINITE);
                mAnimator.addUpdateListener(animation ->
                        itemView.setAlpha((Float) animation.getAnimatedValue()));
                mAnimator.start();
            } else if (!mAnimator.isRunning()) {
                mAnimator.start();
            }
        }

        public void stop() {
            if (mAnimator != null) {
                mAnimator.cancel();
                mAnimator = null;
            }
            itemView.setAlpha(1.0f);
        }

        @Synthetic
        ValueAnimator getAnimator() {
            return mAnimator;
        }
    }
}
