package in.rahulja.materialhn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.robolectric.Shadows.shadowOf;

import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.fragment.app.FragmentActivity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import in.rahulja.materialhn.accounts.UserServices;
import in.rahulja.materialhn.data.FavoriteManager;
import in.rahulja.materialhn.data.Item;
import in.rahulja.materialhn.data.ItemManager;
import in.rahulja.materialhn.data.SessionManager;
import in.rahulja.materialhn.data.WebItem;
import in.rahulja.materialhn.widget.PopupMenu;
import in.rahulja.materialhn.widget.StoryRecyclerViewAdapter;
import io.reactivex.rxjava3.disposables.Disposable;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.S)
public class ListFragmentErrorTest {

    @Mock
    ApplicationComponent mApplicationComponent;

    private ItemManager mItemManager;
    private ListFragment mFragment;
    private final List<Integer> mSyncCacheModes = new CopyOnWriteArrayList<>();
    private final AtomicReference<Item[]> mSyncResult = new AtomicReference<>(new Item[0]);
    private final AtomicReference<java.util.concurrent.CountDownLatch> mNetworkBlockLatch =
            new AtomicReference<>();

    @Before
    public void setUp() throws Exception {
        MockitoAnnotations.openMocks(this);
        mItemManager = mock(ItemManager.class);
        when(mItemManager.getStories(any(String.class), anyInt())).thenAnswer(invocation -> {
            mSyncCacheModes.add(invocation.getArgument(1));
            java.util.concurrent.CountDownLatch block = mNetworkBlockLatch.get();
            if (block != null && invocation.getArgument(1, Integer.class) == ItemManager.MODE_NETWORK) {
                block.await(10, java.util.concurrent.TimeUnit.SECONDS);
            }
            Item[] result = mSyncResult.get();
            return result != null ? result : new Item[0];
        });
        when(mItemManager.getItems(any(String[].class), anyInt(), any())).thenReturn(Disposable.empty());

        TestHostActivity activity = Robolectric.buildActivity(TestHostActivity.class)
                .create().start().resume().get();
        MaterialisticApplication app = (MaterialisticApplication) activity.getApplicationContext();
        app.applicationComponent = mApplicationComponent;

        org.mockito.Mockito.doAnswer(invocation -> {
            ListFragment fragment = invocation.getArgument(0);
            fragment.mHnItemManager = mItemManager;
            fragment.mAlgoliaItemManager = mItemManager;
            fragment.mPopularItemManager = mItemManager;
            fragment.mCustomTabsDelegate = mock(CustomTabsDelegate.class);
            in.rahulja.materialhn.data.MaterialisticDatabase database =
                    mock(in.rahulja.materialhn.data.MaterialisticDatabase.class);
            when(database.getLiveData()).thenReturn(mock(androidx.lifecycle.LiveData.class));
            fragment.mDatabase = database;
            return null;
        }).when(mApplicationComponent).inject(any(ListFragment.class));

        org.mockito.Mockito.doAnswer(invocation -> {
            StoryRecyclerViewAdapter adapter = invocation.getArgument(0);
            setField(adapter, "mItemManager", mItemManager);
            setField(adapter, "mSessionManager", mock(SessionManager.class));
            setField(adapter, "mFavoriteManager", mock(FavoriteManager.class));
            setField(adapter, "mUserServices", mock(UserServices.class));
            in.rahulja.materialhn.data.MaterialisticDatabase database =
                    mock(in.rahulja.materialhn.data.MaterialisticDatabase.class);
            when(database.getLiveData()).thenReturn(mock(androidx.lifecycle.LiveData.class));
            setField(adapter, "mDatabase", database);
            setField(adapter, "mPopupMenu", mock(PopupMenu.class));
            setField(adapter, "mAlertDialogBuilder", mock(AlertDialogBuilder.class));
            return null;
        }).when(mApplicationComponent).inject(any(StoryRecyclerViewAdapter.class));

        mFragment = new ListFragment();
        Bundle arguments = new Bundle();
        arguments.putString(ListFragment.EXTRA_FILTER, ItemManager.TOP_FETCH_MODE);
        arguments.putString(ListFragment.EXTRA_ITEM_MANAGER,
                in.rahulja.materialhn.data.HackerNewsClient.class.getName());
        mFragment.setArguments(arguments);
        activity.getSupportFragmentManager().beginTransaction()
                .add(android.R.id.content, mFragment)
                .commitNow();
        waitFor("initial empty state", () -> viewById(R.id.empty_search).getVisibility() == View.VISIBLE);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                java.lang.reflect.Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    public static class TestHostActivity extends FragmentActivity implements MultiPaneListener {
        @Override
        public void onItemSelected(WebItem item) {
        }

        @Override
        public WebItem getSelectedItem() {
            return null;
        }

        @Override
        public boolean isMultiPane() {
            return false;
        }
    }

    private View viewById(int id) {
        return mFragment.getView().findViewById(id);
    }

    private View errorView() {
        return viewById(R.id.empty);
    }

    private void waitFor(String description, BooleanSupplier condition) throws Exception {
        long deadline = System.currentTimeMillis() + 10000;
        while (!condition.getAsBoolean()) {
            shadowOf(Looper.getMainLooper()).idle();
            if (System.currentTimeMillis() > deadline) {
                fail("Timed out waiting for " + description);
            }
            Thread.sleep(10);
        }
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void feedError_showsRetryInsteadOfEmptyMessage() {
        mFragment.getAdapter().setLoading(true);
        mFragment.onItemsLoaded(null);
        assertEquals(View.VISIBLE, errorView().getVisibility());
        assertEquals(View.GONE, viewById(R.id.empty_search).getVisibility());
        assertEquals(View.INVISIBLE, viewById(R.id.recycler_view).getVisibility());
        View retry = errorView().findViewById(R.id.button_retry);
        assertNotNull(retry);
        assertEquals(View.VISIBLE, retry.getVisibility());
        TextView errorText = (TextView) ((ViewGroup) errorView()).getChildAt(0);
        assertEquals(mFragment.getString(R.string.connection_error), errorText.getText().toString());
        assertFalse(mFragment.getAdapter().isLoading());
    }

    @Test
    public void retry_requestsNetworkAndClearsError() throws Exception {
        mFragment.onItemsLoaded(null);
        View retry = errorView().findViewById(R.id.button_retry);
        assertNotNull(retry);
        assertEquals(View.VISIBLE, errorView().getVisibility());

        Item success = mock(Item.class);
        when(success.getId()).thenReturn("9");
        when(success.getLongId()).thenReturn(9L);
        when(success.getRank()).thenReturn(9);
        when(success.getLocalRevision()).thenReturn(1);
        mSyncResult.set(new Item[]{success});
        mSyncCacheModes.clear();

        java.util.concurrent.CountDownLatch block = new java.util.concurrent.CountDownLatch(1);
        mNetworkBlockLatch.set(block);
        retry.performClick();
        waitFor("network refresh dispatched", () -> mSyncCacheModes.contains(ItemManager.MODE_NETWORK));
        mNetworkBlockLatch.set(null);
        block.countDown();
        waitFor("error cleared", () -> errorView().getVisibility() == View.GONE);
        assertEquals(View.VISIBLE, viewById(R.id.recycler_view).getVisibility());
        assertEquals(View.GONE, viewById(R.id.empty_search).getVisibility());
        assertFalse(mFragment.getAdapter().isLoading());
    }

    @Test
    public void retry_keepsLoadingUntilTerminalState() throws Exception {
        mFragment.onItemsLoaded(null);
        View retry = errorView().findViewById(R.id.button_retry);
        assertNotNull(retry);
        assertEquals(View.VISIBLE, errorView().getVisibility());

        Item success = mock(Item.class);
        when(success.getId()).thenReturn("9");
        when(success.getLongId()).thenReturn(9L);
        when(success.getRank()).thenReturn(9);
        when(success.getLocalRevision()).thenReturn(1);
        mSyncResult.set(new Item[]{success});
        mSyncCacheModes.clear();

        java.util.concurrent.CountDownLatch block = new java.util.concurrent.CountDownLatch(1);
        mNetworkBlockLatch.set(block);
        retry.performClick();
        waitFor("network refresh dispatched", () -> mSyncCacheModes.contains(ItemManager.MODE_NETWORK));
        // Loading state has been delivered to the observer; network is still blocked.
        // Adapter must stay in loading state (no premature setItems from stale state).
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue("loading must stay true after retry click until terminal state",
                mFragment.getAdapter().isLoading());
        assertEquals(View.VISIBLE, errorView().getVisibility());

        mNetworkBlockLatch.set(null);
        block.countDown();
        waitFor("terminal state", () -> errorView().getVisibility() == View.GONE);
        assertFalse(mFragment.getAdapter().isLoading());
    }
}
