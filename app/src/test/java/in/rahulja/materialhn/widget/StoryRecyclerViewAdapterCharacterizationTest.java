package in.rahulja.materialhn.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.robolectric.Shadows.shadowOf;

import android.net.Uri;
import android.os.Build;
import android.os.Looper;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.LiveData;
import androidx.recyclerview.widget.RecyclerView;
import in.rahulja.materialhn.AlertDialogBuilder;
import in.rahulja.materialhn.ApplicationComponent;
import in.rahulja.materialhn.MaterialisticApplication;
import in.rahulja.materialhn.MultiPaneListener;
import in.rahulja.materialhn.accounts.UserServices;
import in.rahulja.materialhn.data.FavoriteManager;
import in.rahulja.materialhn.data.Item;
import in.rahulja.materialhn.data.ItemManager;
import in.rahulja.materialhn.data.MaterialisticDatabase;
import in.rahulja.materialhn.data.ResponseListener;
import in.rahulja.materialhn.data.SessionManager;
import in.rahulja.materialhn.data.WebItem;
import io.reactivex.rxjava3.disposables.Disposable;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.S)
public class StoryRecyclerViewAdapterCharacterizationTest {

    @Mock ApplicationComponent mComponent;
    @Mock ItemManager mItemManager;
    @Mock SessionManager mSessionManager;
    @Mock FavoriteManager mFavoriteManager;
    @Mock UserServices mUserServices;
    @Mock PopupMenu mPopupMenu;
    @Mock AlertDialogBuilder mAlertDialogBuilder;
    @Mock MaterialisticDatabase mDatabase;
    @Mock LiveData<Uri> mLiveData;

    private TestHostActivity mActivity;
    private StoryRecyclerViewAdapter mAdapter;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        when(mDatabase.getLiveData()).thenReturn(mLiveData);
        when(mItemManager.getItems(any(String[].class), anyInt(), any()))
                .thenReturn(Disposable.empty());

        mActivity = Robolectric.buildActivity(TestHostActivity.class).create().get();
        MaterialisticApplication app = (MaterialisticApplication) mActivity.getApplicationContext();
        app.applicationComponent = mComponent;
        doAnswer(
                        invocation -> {
                            StoryRecyclerViewAdapter adapter = invocation.getArgument(0);
                            adapter.mItemManager = mItemManager;
                            adapter.mSessionManager = mSessionManager;
                            adapter.mDatabase = mDatabase;
                            adapter.mFavoriteManager = mFavoriteManager;
                            adapter.mUserServices = mUserServices;
                            adapter.mPopupMenu = mPopupMenu;
                            adapter.mAlertDialogBuilder = mAlertDialogBuilder;
                            return null;
                        })
                .when(mComponent)
                .inject(any(StoryRecyclerViewAdapter.class));

        mAdapter = new StoryRecyclerViewAdapter(mActivity);
    }

    @Test
    public void loadingAndItemsDriveCountAndSkeletonState() {
        mAdapter.setLoading(true);
        assertTrue(mAdapter.isLoading());
        assertEquals(StoryRecyclerViewAdapter.SKELETON_COUNT, mAdapter.getItemCount());
        assertEquals(
                StoryRecyclerViewAdapter.getViewTypeSkeleton(), mAdapter.getItemViewType(0));

        Item item = mock(Item.class);
        when(item.getId()).thenReturn("1");
        when(item.getLocalRevision()).thenReturn(1);
        mAdapter.setItems(new Item[] {item});

        assertFalse(mAdapter.isLoading());
        assertEquals(1, mAdapter.getItemCount());
        assertEquals(1, mAdapter.getItems().size());
        mAdapter.setLoading(true);
        assertEquals(1, mAdapter.getItemCount());
    }

    @Test
    public void loadItemBatchesPendingIdsAndUpdatesExistingItem() {
        Item item = mock(Item.class);
        when(item.getId()).thenReturn("1");
        AtomicInteger revision = new AtomicInteger(-1);
        when(item.getLocalRevision()).thenAnswer(invocation -> revision.get());
        doAnswer(invocation -> { revision.set(invocation.getArgument(0)); return null; })
                .when(item)
                .setLocalRevision(anyInt());
        mAdapter.setItems(new Item[] {item});

        mAdapter.loadItem(0);
        assertEquals(0, revision.get());
        shadowOf(Looper.getMainLooper()).idle();

        ArgumentCaptor<ResponseListener<Item[]>> listenerCaptor =
                ArgumentCaptor.forClass(ResponseListener.class);
        verify(mItemManager)
                .getItems(eq(new String[] {"1"}), eq(ItemManager.MODE_DEFAULT), listenerCaptor.capture());

        Item loaded = mock(Item.class);
        when(loaded.getId()).thenReturn("1");
        listenerCaptor.getValue().onResponse(new Item[] {loaded});
        verify(item).populate(loaded);
    }

    @Test
    public void attachObservesDatabaseAndDetachRemovesObserver() {
        RecyclerView recyclerView = new RecyclerView(mActivity);
        mAdapter.onAttachedToRecyclerView(recyclerView);
        verify(mLiveData).observeForever(any());
        mAdapter.onDetachedFromRecyclerView(recyclerView);
        verify(mLiveData).removeObserver(any());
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
}
