package in.rahulja.materialhn.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.robolectric.Shadows.shadowOf;

import android.animation.ValueAnimator;
import android.os.Build;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import in.rahulja.materialhn.AlertDialogBuilder;
import in.rahulja.materialhn.ApplicationComponent;
import in.rahulja.materialhn.ListActivity;
import in.rahulja.materialhn.MaterialisticApplication;
import in.rahulja.materialhn.R;
import in.rahulja.materialhn.accounts.UserServices;
import in.rahulja.materialhn.data.FavoriteManager;
import in.rahulja.materialhn.data.Item;
import in.rahulja.materialhn.data.ItemManager;
import in.rahulja.materialhn.data.ResponseListener;
import in.rahulja.materialhn.data.SessionManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import io.reactivex.rxjava3.disposables.Disposable;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.S)
public class StorySkeletonPlaceholderTest {

    @Mock
    ApplicationComponent mApplicationComponent;

    private ListActivity mActivity;
    private FrameLayout mContainer;
    private RecyclerView mRecyclerView;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        mActivity = Robolectric.buildActivity(ListActivity.class).get();
        mContainer = new FrameLayout(mActivity);
        mActivity.setContentView(mContainer);
        mRecyclerView = new RecyclerView(mActivity);
        mRecyclerView.setLayoutManager(new LinearLayoutManager(mActivity));
        mContainer.addView(mRecyclerView);
        MaterialisticApplication app = (MaterialisticApplication) mActivity.getApplicationContext();
        app.applicationComponent = mApplicationComponent;

        org.mockito.Mockito.doAnswer(invocation -> {
            StoryRecyclerViewAdapter adapter = invocation.getArgument(0);
            adapter.mItemManager = mock(ItemManager.class);
            adapter.mSessionManager = mock(SessionManager.class);
            adapter.mFavoriteManager = mock(FavoriteManager.class);
            adapter.mUserServices = mock(UserServices.class);
            in.rahulja.materialhn.data.MaterialisticDatabase database =
                    mock(in.rahulja.materialhn.data.MaterialisticDatabase.class);
            when(database.getLiveData()).thenReturn(mock(androidx.lifecycle.LiveData.class));
            adapter.mDatabase = database;
            adapter.mPopupMenu = mock(PopupMenu.class);
            adapter.mAlertDialogBuilder = mock(AlertDialogBuilder.class);
            return null;
        }).when(mApplicationComponent).inject(any(StoryRecyclerViewAdapter.class));
    }

    @Test
    public void testInitialLoadingState_ShowsSkeletonCountAndType() {
        StoryRecyclerViewAdapter adapter = new StoryRecyclerViewAdapter(mActivity);
        mRecyclerView.setAdapter(adapter);

        assertEquals(0, adapter.getItemCount());

        adapter.setLoading(true);
        assertTrue(adapter.isLoading());
        assertEquals(StoryRecyclerViewAdapter.SKELETON_COUNT, adapter.getItemCount());

        int skeletonType = StoryRecyclerViewAdapter.getViewTypeSkeleton();
        assertEquals(2, skeletonType);
        for (int i = 0; i < StoryRecyclerViewAdapter.SKELETON_COUNT; i++) {
            assertEquals(skeletonType, adapter.getItemViewType(i));
        }

        adapter.setLoading(false);
        assertEquals(0, adapter.getItemCount());
    }

    @Test
    public void testUnhydratedStoryItems_ReturnSkeletonViewType() {
        StoryRecyclerViewAdapter adapter = new StoryRecyclerViewAdapter(mActivity);
        mRecyclerView.setAdapter(adapter);

        Item unhydrated1 = mock(Item.class);
        when(unhydrated1.getId()).thenReturn("1");
        when(unhydrated1.getLongId()).thenReturn(1L);
        when(unhydrated1.getLocalRevision()).thenReturn(0);

        Item unhydrated2 = mock(Item.class);
        when(unhydrated2.getId()).thenReturn("2");
        when(unhydrated2.getLongId()).thenReturn(2L);
        when(unhydrated2.getLocalRevision()).thenReturn(-1);

        adapter.setItems(new Item[]{unhydrated1, unhydrated2});

        assertEquals(2, adapter.getItemCount());
        int skeletonType = StoryRecyclerViewAdapter.getViewTypeSkeleton();
        assertEquals(skeletonType, adapter.getItemViewType(0));
        assertEquals(skeletonType, adapter.getItemViewType(1));
    }

    @Test
    public void testHydratedStoryItems_ReturnCardOrFlatViewType() {
        StoryRecyclerViewAdapter adapter = new StoryRecyclerViewAdapter(mActivity);
        mRecyclerView.setAdapter(adapter);

        Item hydrated = mock(Item.class);
        when(hydrated.getId()).thenReturn("1");
        when(hydrated.getLongId()).thenReturn(1L);
        when(hydrated.getLocalRevision()).thenReturn(1);
        when(hydrated.getRank()).thenReturn(1);

        adapter.setItems(new Item[]{hydrated});

        assertEquals(1, adapter.getItemCount());
        assertEquals(ListRecyclerViewAdapter.VIEW_TYPE_CARD, adapter.getItemViewType(0));

        adapter.setCardViewEnabled(false);
        assertEquals(ListRecyclerViewAdapter.VIEW_TYPE_FLAT, adapter.getItemViewType(0));
    }

    @Test
    public void testOnCreateViewHolder_InflatesSkeletonViewHolderAndViews() {
        StoryRecyclerViewAdapter adapter = new StoryRecyclerViewAdapter(mActivity);
        mRecyclerView.setAdapter(adapter);

        int skeletonType = StoryRecyclerViewAdapter.getViewTypeSkeleton();
        RecyclerView.ViewHolder holder = adapter.onCreateViewHolder(mRecyclerView, skeletonType);

        assertTrue(holder instanceof StoryRecyclerViewAdapter.SkeletonViewHolder);
        assertNotNull(holder.itemView.findViewById(R.id.skeleton_score));
        assertNotNull(holder.itemView.findViewById(R.id.skeleton_title_1));
        assertNotNull(holder.itemView.findViewById(R.id.skeleton_title_2));
        assertNotNull(holder.itemView.findViewById(R.id.skeleton_subtitle));
        assertNotNull(holder.itemView.findViewById(R.id.skeleton_comment));
    }

    @Test
    public void testSkeletonViewHolder_AnimationLifecycle() {
        StoryRecyclerViewAdapter adapter = new StoryRecyclerViewAdapter(mActivity);
        mRecyclerView.setAdapter(adapter);

        int skeletonType = StoryRecyclerViewAdapter.getViewTypeSkeleton();
        StoryRecyclerViewAdapter.SkeletonViewHolder holder =
                (StoryRecyclerViewAdapter.SkeletonViewHolder) adapter.onCreateViewHolder(mRecyclerView, skeletonType);

        adapter.onBindViewHolder(holder, 0);

        ValueAnimator animator = holder.getAnimator();
        assertNotNull(animator);
        assertTrue(animator.isRunning());
        assertEquals(900L, animator.getDuration());
        assertEquals(ValueAnimator.REVERSE, animator.getRepeatMode());
        assertTrue(animator.getRepeatCount() == ValueAnimator.INFINITE || animator.getRepeatCount() == 1);

        adapter.onViewDetachedFromWindow(holder);
        assertNull(holder.getAnimator());
        assertEquals(1.0f, holder.itemView.getAlpha(), 0.001f);

        adapter.onViewAttachedToWindow(holder);
        assertNotNull(holder.getAnimator());
        assertTrue(holder.getAnimator().isRunning());

        adapter.onViewRecycled(holder);
        assertNull(holder.getAnimator());
        assertEquals(1.0f, holder.itemView.getAlpha(), 0.001f);
    }

    private static class StubItem {
        final Item item;
        final AtomicInteger revision;

        StubItem(Item item, AtomicInteger revision) {
            this.item = item;
            this.revision = revision;
        }
    }

    private static class CapturedBatch {
        String[] ids;
        ResponseListener<Item[]> listener;
    }

    private static class CountingUpdateListener implements StoryRecyclerViewAdapter.UpdateListener {
        int errors;

        @Override
        public void onUpdated(boolean showAll, int itemCount, View.OnClickListener actionClickListener) {
        }

        @Override
        public void onLoadError() {
            errors++;
        }
    }

    private StubItem stubItem(String id, long longId, int rank, int initialRevision, String title) {
        Item item = mock(Item.class);
        AtomicInteger revision = new AtomicInteger(initialRevision);
        AtomicReference<String> displayedTitle = new AtomicReference<>(title);
        when(item.getId()).thenReturn(id);
        when(item.getLongId()).thenReturn(longId);
        when(item.getRank()).thenReturn(rank);
        when(item.getLocalRevision()).thenAnswer(invocation -> revision.get());
        when(item.getDisplayedTitle()).thenAnswer(invocation -> displayedTitle.get());
        when(item.getTitle()).thenAnswer(invocation -> displayedTitle.get());
        org.mockito.Mockito.doAnswer(invocation -> {
            revision.set(1);
            Item source = invocation.getArgument(0);
            if (source != null && source.getTitle() != null) {
                displayedTitle.set(source.getTitle());
            }
            return null;
        }).when(item).populate(any(Item.class));
        org.mockito.Mockito.doAnswer(invocation -> {
            revision.set(invocation.getArgument(0));
            return null;
        }).when(item).setLocalRevision(anyInt());
        return new StubItem(item, revision);
    }

    private StoryRecyclerViewAdapter createAdapter(List<CapturedBatch> batches) {
        StoryRecyclerViewAdapter adapter = new StoryRecyclerViewAdapter(mActivity);
        mRecyclerView.setAdapter(adapter);
        ItemManager manager = mock(ItemManager.class);
        when(manager.getItems(any(String[].class), anyInt(), any(ResponseListener.class)))
                .thenAnswer(invocation -> {
                    CapturedBatch batch = new CapturedBatch();
                    batch.ids = invocation.getArgument(0);
                    batch.listener = invocation.getArgument(2);
                    batches.add(batch);
                    return Disposable.empty();
                });
        adapter.mItemManager = manager;
        return adapter;
    }

    private void dispatchPending() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void allVisibleItemsFail_removesSkeletonsAndReportsError() {
        List<CapturedBatch> batches = new ArrayList<>();
        StoryRecyclerViewAdapter adapter = createAdapter(batches);
        CountingUpdateListener listener = new CountingUpdateListener();
        adapter.setUpdateListener(listener);
        StubItem first = stubItem("1", 1L, 1, -1, null);
        StubItem second = stubItem("2", 2L, 2, -1, null);
        adapter.setItems(new Item[]{first.item, second.item});
        adapter.loadItem(0);
        adapter.loadItem(1);
        dispatchPending();
        assertEquals(1, batches.size());
        batches.get(0).listener.onError("failed");
        assertEquals(0, adapter.getItems().size());
        assertEquals(0, adapter.getItemCount());
        assertEquals(1, listener.errors);
    }

    @Test
    public void partialFailure_keepsLoadedRowsAndRemovesOnlyFailedIds() {
        List<CapturedBatch> batches = new ArrayList<>();
        StoryRecyclerViewAdapter adapter = createAdapter(batches);
        CountingUpdateListener listener = new CountingUpdateListener();
        adapter.setUpdateListener(listener);
        StubItem first = stubItem("1", 1L, 1, -1, null);
        StubItem second = stubItem("2", 2L, 2, -1, null);
        adapter.setItems(new Item[]{first.item, second.item});
        adapter.loadItem(0);
        adapter.loadItem(1);
        dispatchPending();
        assertEquals(1, batches.size());
        StubItem loaded = stubItem("1", 1L, 1, 1, "Loaded");
        batches.get(0).listener.onResponse(new Item[]{loaded.item});
        assertEquals(1, adapter.getItems().size());
        assertEquals("1", adapter.getItems().get(0).getId());
        assertEquals(1, listener.errors);
    }

    @Test
    public void firstBatchFailsWhileSecondInFlight_waits() {
        List<CapturedBatch> batches = new ArrayList<>();
        StoryRecyclerViewAdapter adapter = createAdapter(batches);
        CountingUpdateListener listener = new CountingUpdateListener();
        adapter.setUpdateListener(listener);
        StubItem first = stubItem("1", 1L, 1, -1, null);
        StubItem second = stubItem("2", 2L, 2, -1, null);
        adapter.setItems(new Item[]{first.item, second.item});
        adapter.loadItem(0);
        dispatchPending();
        adapter.loadItem(1);
        dispatchPending();
        assertEquals(2, batches.size());
        assertTrue(Arrays.equals(new String[]{"1"}, batches.get(0).ids));
        assertTrue(Arrays.equals(new String[]{"2"}, batches.get(1).ids));
        batches.get(0).listener.onError("failed");
        assertEquals(0, listener.errors);
        assertEquals(1, adapter.getItems().size());
        assertEquals("2", adapter.getItems().get(0).getId());
        StubItem loaded = stubItem("2", 2L, 2, 1, "Loaded");
        batches.get(1).listener.onResponse(new Item[]{loaded.item});
        assertEquals(1, adapter.getItems().size());
        assertEquals("2", adapter.getItems().get(0).getId());
        assertEquals(1, listener.errors);
    }

    @Test
    public void staleBatchFailureAfterRefresh_doesNotDeleteNewPlaceholdersOrReportError() {
        List<CapturedBatch> batches = new ArrayList<>();
        StoryRecyclerViewAdapter adapter = createAdapter(batches);
        CountingUpdateListener listener = new CountingUpdateListener();
        adapter.setUpdateListener(listener);
        StubItem firstA = stubItem("1", 1L, 1, -1, null);
        StubItem secondA = stubItem("2", 2L, 2, -1, null);
        adapter.setItems(new Item[]{firstA.item, secondA.item});
        adapter.loadItem(0);
        adapter.loadItem(1);
        dispatchPending();
        assertEquals(1, batches.size());

        StubItem firstB = stubItem("1", 1L, 1, -1, null);
        StubItem secondB = stubItem("2", 2L, 2, -1, null);
        adapter.setItems(new Item[]{firstB.item, secondB.item});
        adapter.loadItem(0);
        adapter.loadItem(1);
        dispatchPending();
        assertEquals(2, batches.size());

        batches.get(0).listener.onError("stale failure");
        assertEquals(2, adapter.getItems().size());
        assertEquals(0, listener.errors);
        assertEquals(1, adapter.mLoadState.mDetailRequestsInFlight);

        StubItem loaded1 = stubItem("1", 1L, 1, 1, "Loaded 1");
        StubItem loaded2 = stubItem("2", 2L, 2, 1, "Loaded 2");
        batches.get(1).listener.onResponse(new Item[]{loaded1.item, loaded2.item});
        assertEquals(2, adapter.getItems().size());
        assertEquals("Loaded 1", firstB.item.getDisplayedTitle());
        assertEquals("Loaded 2", secondB.item.getDisplayedTitle());
        assertEquals(0, listener.errors);
        assertEquals(0, adapter.mLoadState.mDetailRequestsInFlight);
    }

    @Test
    public void pendingIdsBeforeRefresh_areNotDispatchedAfterRefresh() {
        List<CapturedBatch> batches = new ArrayList<>();
        StoryRecyclerViewAdapter adapter = createAdapter(batches);
        StubItem firstOld = stubItem("1", 1L, 1, -1, null);
        StubItem secondOld = stubItem("2", 2L, 2, -1, null);
        adapter.setItems(new Item[]{firstOld.item, secondOld.item});
        adapter.loadItem(0);
        adapter.loadItem(1);
        assertEquals(2, adapter.mLoadState.mPendingIds.size());

        StubItem firstNew = stubItem("3", 3L, 1, -1, null);
        StubItem secondNew = stubItem("4", 4L, 2, -1, null);
        adapter.setItems(new Item[]{firstNew.item, secondNew.item});
        assertTrue(adapter.mLoadState.mPendingIds.isEmpty());

        dispatchPending();
        assertEquals(0, batches.size());

        adapter.loadItem(0);
        adapter.loadItem(1);
        dispatchPending();
        assertEquals(1, batches.size());
        assertTrue(Arrays.equals(new String[]{"3", "4"}, batches.get(0).ids));
    }

    @Test
    public void pendingDetailErrorBeforeRefresh_doesNotFireOnNextSuccessfulBatch() {
        List<CapturedBatch> batches = new ArrayList<>();
        StoryRecyclerViewAdapter adapter = createAdapter(batches);
        CountingUpdateListener listener = new CountingUpdateListener();
        adapter.setUpdateListener(listener);
        StubItem first = stubItem("1", 1L, 1, -1, null);
        StubItem second = stubItem("2", 2L, 2, -1, null);
        adapter.setItems(new Item[]{first.item, second.item});
        adapter.loadItem(0);
        dispatchPending();
        adapter.loadItem(1);
        dispatchPending();
        assertEquals(2, batches.size());

        batches.get(0).listener.onError("failed");
        assertEquals(0, listener.errors);
        assertTrue(adapter.mLoadState.mDetailErrorPending);

        StubItem refreshedFirst = stubItem("1", 1L, 1, -1, null);
        StubItem refreshedSecond = stubItem("2", 2L, 2, -1, null);
        adapter.setItems(new Item[]{refreshedFirst.item, refreshedSecond.item});
        assertFalse(adapter.mLoadState.mDetailErrorPending);

        batches.get(1).listener.onError("stale failure");
        assertEquals(0, listener.errors);
        assertFalse(adapter.mLoadState.mDetailErrorPending);

        adapter.loadItem(0);
        adapter.loadItem(1);
        dispatchPending();
        assertEquals(3, batches.size());

        StubItem loaded1 = stubItem("1", 1L, 1, 1, "Loaded 1");
        StubItem loaded2 = stubItem("2", 2L, 2, 1, "Loaded 2");
        batches.get(2).listener.onResponse(new Item[]{loaded1.item, loaded2.item});
        assertEquals("Loaded 1", refreshedFirst.item.getDisplayedTitle());
        assertEquals("Loaded 2", refreshedSecond.item.getDisplayedTitle());
        assertEquals(0, listener.errors);
        assertEquals(0, adapter.mLoadState.mDetailRequestsInFlight);
    }

    @Test
    public void nullBatchResponse_removesPlaceholdersAndReportsError() {
        List<CapturedBatch> batches = new ArrayList<>();
        StoryRecyclerViewAdapter adapter = createAdapter(batches);
        CountingUpdateListener listener = new CountingUpdateListener();
        adapter.setUpdateListener(listener);
        StubItem first = stubItem("1", 1L, 1, -1, null);
        StubItem second = stubItem("2", 2L, 2, -1, null);
        adapter.setItems(new Item[]{first.item, second.item});
        adapter.loadItem(0);
        adapter.loadItem(1);
        dispatchPending();
        assertEquals(1, batches.size());
        batches.get(0).listener.onResponse((Item[]) null);
        assertEquals(0, adapter.getItems().size());
        assertEquals(0, adapter.getItemCount());
        assertEquals(1, listener.errors);
        assertEquals(0, adapter.mLoadState.mDetailRequestsInFlight);
    }
}
