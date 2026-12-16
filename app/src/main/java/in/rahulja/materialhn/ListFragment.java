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

import static in.rahulja.materialhn.DataModule.ALGOLIA;
import static in.rahulja.materialhn.DataModule.HN;
import static in.rahulja.materialhn.DataModule.POPULAR;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.snackbar.Snackbar;
import in.rahulja.materialhn.annotation.Synthetic;
import in.rahulja.materialhn.data.AlgoliaClient;
import in.rahulja.materialhn.data.AlgoliaPopularClient;
import in.rahulja.materialhn.data.FavoriteManager;
import in.rahulja.materialhn.data.Item;
import in.rahulja.materialhn.data.ItemManager;
import in.rahulja.materialhn.data.MaterialisticDatabase;
import in.rahulja.materialhn.widget.AppBarSwipeRefreshLayout;
import in.rahulja.materialhn.widget.StoryRecyclerViewAdapter;
import javax.inject.Inject;
import javax.inject.Named;

/** A fragment that displays a list of stories. */
public class ListFragment extends BaseListFragment {

  public static final String EXTRA_ITEM_MANAGER =
      ListFragment.class.getName() + ".EXTRA_ITEM_MANAGER";
  public static final String EXTRA_FILTER = ListFragment.class.getName() + ".EXTRA_FILTER";
  private static final String STATE_FILTER = "state:filter";
  private static final String STATE_CACHE_MODE = "state:cacheMode";
  private final Preferences.Observable mPreferenceObservable = new Preferences.Observable();
  private final Observer<Uri> mObserver =
      uri -> {
        if (uri == null) {
          return;
        }
        int toastMessageResId = 0;
        if (FavoriteManager.Companion.isAdded(uri)) {
          toastMessageResId = R.string.toast_saved;
        } else if (FavoriteManager.Companion.isRemoved(uri)) {
          toastMessageResId = R.string.toast_removed;
        }
        if (toastMessageResId == 0) {
          return;
        }
        Snackbar.make(mRecyclerView, toastMessageResId, Snackbar.LENGTH_SHORT)
            .setAction(R.string.undo, v -> getAdapter().toggleSave(uri.getLastPathSegment()))
            .show();
      };
  private StoryRecyclerViewAdapter mAdapter;
  private SwipeRefreshLayout mSwipeRefreshLayout;

  @Inject
  @Named(HN)
  ItemManager mHnItemManager;

  @Inject
  @Named(ALGOLIA)
  ItemManager mAlgoliaItemManager;

  @Inject
  @Named(POPULAR)
  ItemManager mPopularItemManager;

  @Inject MaterialisticDatabase mDatabase;

  private StoryListViewModel mStoryListViewModel;
  private View mErrorView;
  private View mEmptyView;
  private RefreshCallback mRefreshCallback;
  private String mFilter;
  private int mCacheMode = ItemManager.MODE_DEFAULT;

  public interface RefreshCallback {
    void onRefreshed();
  }

  /**
   * Called when a fragment is first attached to its context.
   *
   * @param context The context.
   */
  @Override
  public void onAttach(Context context) {
    super.onAttach(context);
    ((MaterialisticApplication) context.getApplicationContext()).applicationComponent.inject(this);
    if (context instanceof RefreshCallback) {
      mRefreshCallback = (RefreshCallback) context;
    }
    mPreferenceObservable.subscribe(
        context,
        this::onPreferenceChanged,
        R.string.pref_highlight_updated,
        R.string.pref_username,
        R.string.pref_auto_viewed);
  }

  /**
   * Called to do initial creation of a fragment.
   *
   * @param savedInstanceState If the fragment is being re-created from a previous saved state, this
   *     is the state.
   */
  @Override
  public void onCreate(@Nullable Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    if (savedInstanceState != null) {
      mFilter = savedInstanceState.getString(STATE_FILTER);
      mCacheMode = savedInstanceState.getInt(STATE_CACHE_MODE);
    } else {
      mFilter = getArguments().getString(EXTRA_FILTER);
    }
  }

  /**
   * Called to have the fragment instantiate its user interface view.
   *
   * @param inflater The LayoutInflater object that can be used to inflate any views in the
   *     fragment,
   * @param container If non-null, this is the parent view that the fragment's UI should be attached
   *     to. The fragment should not add the view itself, but this can be used to generate the
   *     LayoutParams of the view.
   * @param savedInstanceState If non-null, this fragment is being re-constructed from a previous
   *     saved state as given here.
   * @return Return the View for the fragment's UI, or null.
   */
  @Override
  public View onCreateView(
      LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
    final View view = inflater.inflate(R.layout.fragment_list, container, false);
    mErrorView = view.findViewById(R.id.empty);
    mEmptyView = view.findViewById(R.id.empty_search);
    mRecyclerView = view.findViewById(R.id.recycler_view);
    mSwipeRefreshLayout = view.findViewById(R.id.swipe_layout);
    AppBarSwipeRefreshLayout.applyThemedColors(mSwipeRefreshLayout, requireContext());
    if (savedInstanceState == null) {
      mSwipeRefreshLayout.setRefreshing(true);
    }
    mSwipeRefreshLayout.setOnChildScrollUpCallback((parent, child) -> {
      if (mRecyclerView != null && mRecyclerView.getVisibility() == View.VISIBLE) {
        return mRecyclerView.canScrollVertically(-1);
      }
      return false;
    });
    mSwipeRefreshLayout.setOnRefreshListener(this::refreshFromNetwork);
    View retryButton = mErrorView.findViewById(R.id.button_retry);
    if (retryButton != null) {
      retryButton.setOnClickListener(v -> refreshFromNetwork());
    }
    return view;
  }

  /**
   * Called when the fragment's activity has been created and this fragment's view hierarchy
   * instantiated.
   *
   * @param savedInstanceState If the fragment is being re-created from a previous saved state, this
   *     is the state.
   */
  /**
   * Called immediately after {@link #onCreateView(LayoutInflater, ViewGroup, Bundle)} has returned,
   * but before any saved state has been restored in to the view.
   */
  @Override
  public void onViewCreated(View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    mDatabase.getLiveData().observe(getViewLifecycleOwner(), mObserver);
    String managerClassName = getArguments().getString(EXTRA_ITEM_MANAGER);
    ItemManager itemManager;
    if (TextUtils.equals(managerClassName, AlgoliaClient.class.getName())) {
      itemManager = mAlgoliaItemManager;
    } else if (TextUtils.equals(managerClassName, AlgoliaPopularClient.class.getName())) {
      itemManager = mPopularItemManager;
    } else {
      itemManager = mHnItemManager;
    }
    getAdapter().setHotThresHold(AppUtils.HOT_THRESHOLD_NORMAL);
    if (itemManager == mHnItemManager && mFilter != null) {
      switch (mFilter) {
        case ItemManager.BEST_FETCH_MODE:
          getAdapter().setHotThresHold(AppUtils.HOT_THRESHOLD_HIGH);
          break;
        case ItemManager.NEW_FETCH_MODE:
          getAdapter().setHotThresHold(AppUtils.HOT_THRESHOLD_LOW);
          break;
      }
    } else if (itemManager == mPopularItemManager) {
      getAdapter().setHotThresHold(AppUtils.HOT_THRESHOLD_HIGH);
    }
    getAdapter().initDisplayOptions(mRecyclerView);
    getAdapter().setCacheMode(mCacheMode);
    getAdapter()
        .setUpdateListener(
            new StoryRecyclerViewAdapter.UpdateListener() {
              @Override
              public void onUpdated(
                  boolean showAll, int itemCount, View.OnClickListener actionClickListener) {
                if (showAll) {
                  Snackbar.make(
                          mRecyclerView,
                          getResources()
                              .getQuantityString(R.plurals.new_stories_count, itemCount, itemCount),
                          Snackbar.LENGTH_LONG)
                      .setAction(R.string.show_me, actionClickListener)
                      .show();
                } else {
                  final Snackbar snackbar =
                      Snackbar.make(
                          mRecyclerView,
                          getResources()
                              .getQuantityString(
                                  R.plurals.showing_new_stories, itemCount, itemCount),
                          Snackbar.LENGTH_INDEFINITE);
                  snackbar.setAction(R.string.show_all, actionClickListener).show();
                }
              }

              @Override
              public void onLoadError() {
                onItemsLoaded(null);
              }
            });
    mStoryListViewModel =
        new ViewModelProvider(
                this,
                new StoryListViewModel.Factory(itemManager, kotlinx.coroutines.Dispatchers.getIO()))
            .get(StoryListViewModel.class);
    mStoryListViewModel
        .getStoriesLiveData()
        .observe(
            getViewLifecycleOwner(),
            state -> {
              if (state == null) {
                return;
              }
              if (state.getError() != null) {
                getAdapter().setLoading(false);
                onItemsLoaded(null); // Trigger error view (empty list)
                if (state.getError().getMessage() != null) {
                  Toast.makeText(getContext(), state.getError().getMessage(), Toast.LENGTH_SHORT)
                      .show();
                }
              } else {
                if (state.isLoading()) {
                  mSwipeRefreshLayout.setRefreshing(true);
                  if (getAdapter().getItemCount() == 0) {
                    getAdapter().setLoading(true);
                  }
                } else if (state.getCurrent() != null) {
                  mSwipeRefreshLayout.setRefreshing(false);
                  getAdapter().setLoading(false);
                }

                // Deliver content only on terminal states: during loading, previous/current
                // are stale, and onItemsLoaded->setItems would clear loading synchronously.
                if (!state.isLoading()) {
                  if (state.getPrevious() != null) {
                    onItemsLoaded(state.getPrevious().toArray(new Item[0]));
                  }
                  if (state.getCurrent() != null) {
                    onItemsLoaded(state.getCurrent().toArray(new Item[0]));
                  }
                }
              }
            });
    mStoryListViewModel.getStories(mFilter, mCacheMode);
  }

  /**
   * Called to ask the fragment to save its current dynamic state, so it can later be reconstructed
   * in a new instance of its process is restarted.
   *
   * @param outState Bundle in which to place your saved state.
   */
  @Override
  public void onSaveInstanceState(Bundle outState) {
    super.onSaveInstanceState(outState);
    outState.putString(STATE_FILTER, mFilter);
    outState.putInt(STATE_CACHE_MODE, mCacheMode);
  }

  /** Called when the fragment is no longer attached to its activity. */
  @Override
  public void onDetach() {
    mPreferenceObservable.unsubscribe(getActivity());
    mRefreshCallback = null;
    super.onDetach();
  }

  /**
   * Filters the list of stories.
   *
   * @param filter The filter to apply.
   */
  public void filter(String filter) {
    mFilter = filter;
    getAdapter().setHighlightUpdated(false);
    mSwipeRefreshLayout.setRefreshing(true);
    refresh();
  }

  /**
   * Gets the adapter for the RecyclerView.
   *
   * @return The adapter.
   */
  @Override
  protected StoryRecyclerViewAdapter getAdapter() {
    if (mAdapter == null) {
      mAdapter = new StoryRecyclerViewAdapter(getContext());
    }
    return mAdapter;
  }

  private void onPreferenceChanged(int key, boolean contextChanged) {
    if (!contextChanged) {
      getAdapter().initDisplayOptions(mRecyclerView);
    }
  }

  private void refreshFromNetwork() {
    mCacheMode = ItemManager.MODE_NETWORK;
    getAdapter().setCacheMode(mCacheMode);
    refresh();
  }

  private void refresh() {
    getAdapter().setShowAll(true);
    if (getAdapter().getItemCount() == 0) {
      getAdapter().setLoading(true);
    }
    mStoryListViewModel.refreshStories(mFilter, mCacheMode);
  }

  @Synthetic
  void onItemsLoaded(Item[] items) {
    if (!isAttached()) {
      return;
    }
    if (items == null) {
      getAdapter().setLoading(false);
      mSwipeRefreshLayout.setRefreshing(false);
      if (getAdapter().getItems() == null || getAdapter().getItems().size() == 0) {
        mEmptyView.setVisibility(View.GONE);
        mRecyclerView.setVisibility(View.INVISIBLE);
        mErrorView.setVisibility(View.VISIBLE);
      } else {
        Toast.makeText(getActivity(), getString(R.string.connection_error), Toast.LENGTH_SHORT)
            .show();
      }
    } else {
      getAdapter().setItems(items);
      if (items.length == 0) {
        mEmptyView.setVisibility(View.VISIBLE);
        mRecyclerView.setVisibility(View.INVISIBLE);
      } else {
        mEmptyView.setVisibility(View.GONE);
        mRecyclerView.setVisibility(View.VISIBLE);
      }
      mErrorView.setVisibility(View.GONE);
      mSwipeRefreshLayout.setRefreshing(false);
      if (mRefreshCallback != null) {
        mRefreshCallback.onRefreshed();
      }
    }
  }
}
