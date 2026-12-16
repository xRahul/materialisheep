package in.rahulja.materialhn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Parcelable;
import android.view.MenuItem;
import android.view.View;

import androidx.appcompat.view.menu.MenuBuilder;
import androidx.test.core.app.ApplicationProvider;
import androidx.viewpager2.widget.ViewPager2;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.util.ArrayList;
import java.util.List;

import in.rahulja.materialhn.accounts.UserServices;
import in.rahulja.materialhn.data.FavoriteManager;
import in.rahulja.materialhn.data.Item;
import in.rahulja.materialhn.data.ItemManager;
import in.rahulja.materialhn.data.ResponseListener;
import in.rahulja.materialhn.data.SessionManager;
import io.reactivex.rxjava3.disposables.Disposable;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.S)
public class ItemActivityTest {

    @Mock
    ApplicationComponent mApplicationComponent;

    private final List<ResponseListener<Item>> mCapturedListeners = new ArrayList<>();
    private final List<Integer> mCapturedCacheModes = new ArrayList<>();

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        mCapturedListeners.clear();
        mCapturedCacheModes.clear();
        Context context = ApplicationProvider.getApplicationContext();
        MaterialisticApplication app = (MaterialisticApplication) context;
        app.applicationComponent = mApplicationComponent;

        org.mockito.Mockito.doAnswer(invocation -> {
            ItemActivity activity = invocation.getArgument(0);
            ItemManager itemManager = mock(ItemManager.class);
            org.mockito.Mockito.when(itemManager.getItem(eq("42"), anyInt(), any()))
                    .thenAnswer(inv -> {
                        ResponseListener<Item> listener = inv.getArgument(2);
                        mCapturedListeners.add(listener);
                        Integer cacheMode = inv.getArgument(1);
                        mCapturedCacheModes.add(cacheMode);
                        return Disposable.empty();
                    });
            activity.mItemManager = itemManager;
            activity.mSessionManager = mock(SessionManager.class);
            activity.mFavoriteManager = mock(FavoriteManager.class);
            activity.mUserServices = mock(UserServices.class);
            activity.mCustomTabsDelegate = mock(CustomTabsDelegate.class);
            activity.mKeyDelegate = mock(KeyDelegate.class);
            activity.mAlertDialogBuilder = mock(AlertDialogBuilder.class);
            in.rahulja.materialhn.data.MaterialisticDatabase database =
                    mock(in.rahulja.materialhn.data.MaterialisticDatabase.class);
            when(database.getLiveData()).thenReturn(mock(androidx.lifecycle.LiveData.class));
            activity.mDatabase = database;
            return null;
        }).when(mApplicationComponent).inject(any(ItemActivity.class));
    }

    private Item mockItem() {
        Item item = mock(Item.class);
        when(item.getId()).thenReturn("42");
        when(item.isStoryType()).thenReturn(true);
        when(item.isFavorite()).thenReturn(false);
        when(item.getUrl()).thenReturn("https://news.ycombinator.com/item?id=42");
        when(item.getDisplayedTitle()).thenReturn("Test Title");
        when(item.getDisplayedAuthor(any(), org.mockito.ArgumentMatchers.anyBoolean(), org.mockito.ArgumentMatchers.anyInt())).thenReturn(new android.text.SpannableString("by test"));
        when(item.getDisplayedTime(any())).thenReturn(new android.text.SpannableString("1 hour ago"));
        when(item.getType()).thenReturn(Item.STORY_TYPE);
        when(item.getSource()).thenReturn("");
        return item;
    }

    private ItemActivity createIdOnlyActivity() {
        Intent intent = new Intent(Intent.ACTION_VIEW).setData(AppUtils.createItemUri("42"));
        return Robolectric.buildActivity(ItemActivity.class, intent).create().get();
    }

    private ResponseListener<Item> lastListener() {
        assertFalse("expected a captured fetch listener", mCapturedListeners.isEmpty());
        return mCapturedListeners.get(mCapturedListeners.size() - 1);
    }

    private MenuBuilder createMenu(ItemActivity activity) {
        MenuBuilder menu = new MenuBuilder(activity);
        activity.onCreateOptionsMenu(menu);
        activity.onPrepareOptionsMenu(menu);
        return menu;
    }

    @Test
    public void idOnlyError_showsRetryAndHidesItemActions() {
        ItemActivity activity = createIdOnlyActivity();
        lastListener().onError("boom");

        assertEquals(View.VISIBLE, activity.findViewById(R.id.item_error).getVisibility());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.button_retry).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.item_loading_progress).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.view_pager).getVisibility());

        MenuBuilder menu = createMenu(activity);
        assertNotNull(menu.findItem(R.id.menu_share));
        assertNotNull(menu.findItem(R.id.menu_external));
        assertFalse(menu.findItem(R.id.menu_share).isVisible());
        assertFalse(menu.findItem(R.id.menu_external).isVisible());
    }

    @Test
    public void nullResponse_showsErrorInsteadOfBlankPager() {
        ItemActivity activity = createIdOnlyActivity();
        lastListener().onResponse(null);

        assertEquals(View.VISIBLE, activity.findViewById(R.id.item_error).getVisibility());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.button_retry).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.item_loading_progress).getVisibility());
        ViewPager2 pager = activity.findViewById(R.id.view_pager);
        assertEquals(View.GONE, pager.getVisibility());
        org.junit.Assert.assertNull(pager.getAdapter());
    }

    @Test
    public void retry_successBindsOriginalItem() {
        ItemActivity activity = createIdOnlyActivity();
        lastListener().onError("boom");
        assertEquals(1, mCapturedListeners.size());

        activity.findViewById(R.id.button_retry).performClick();

        assertEquals(2, mCapturedListeners.size());
        assertEquals(2, mCapturedCacheModes.size());
        assertEquals(mCapturedCacheModes.get(0), mCapturedCacheModes.get(1));
        assertEquals(View.VISIBLE, activity.findViewById(R.id.item_loading_progress).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.item_error).getVisibility());

        lastListener().onResponse(mockItem());

        assertEquals(View.GONE, activity.findViewById(R.id.item_error).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.item_loading_progress).getVisibility());
        ViewPager2 pager = activity.findViewById(R.id.view_pager);
        assertEquals(View.VISIBLE, pager.getVisibility());
        assertNotNull(pager.getAdapter());

        MenuBuilder menu = createMenu(activity);
        assertTrue(menu.findItem(R.id.menu_share).isVisible());
        assertTrue(menu.findItem(R.id.menu_external).isVisible());
    }

    @Test
    public void externalAndShareWithNullItem_doNotCrash() {
        ItemActivity activity = createIdOnlyActivity();
        lastListener().onError("boom");

        MenuItem external = mock(MenuItem.class);
        when(external.getItemId()).thenReturn(R.id.menu_external);
        MenuItem share = mock(MenuItem.class);
        when(share.getItemId()).thenReturn(R.id.menu_share);

        assertTrue(activity.onOptionsItemSelected(external));
        assertTrue(activity.onOptionsItemSelected(share));
        assertFalse(activity.isFinishing());
    }

    @Test
    public void nullItemExtra_finishesWithoutNPE() {
        Intent intent = new Intent();
        intent.putExtra(ItemActivity.EXTRA_ITEM, (Parcelable) null);
        ItemActivity activity = Robolectric.buildActivity(ItemActivity.class, intent).create().get();
        assertTrue(activity.isFinishing());
    }

    @Test
    public void wrongTypeItemExtra_finishesWithoutNPE() {
        Intent intent = new Intent();
        intent.putExtra(ItemActivity.EXTRA_ITEM, "not-an-item");
        ItemActivity activity = Robolectric.buildActivity(ItemActivity.class, intent).create().get();
        assertTrue(activity.isFinishing());
    }

    @Test
    public void secondSuccess_doesNotRebind() {
        ItemActivity activity = createIdOnlyActivity();
        Item item = mockItem();
        lastListener().onResponse(item);

        int tabCount = ((com.google.android.material.tabs.TabLayout) activity.findViewById(R.id.tab_layout)).getTabCount();
        assertTrue("expected tabs bound on first success", tabCount > 0);
        Object adapterAfterFirstSuccess = ((ViewPager2) activity.findViewById(R.id.view_pager)).getAdapter();
        assertNotNull(adapterAfterFirstSuccess);

        lastListener().onResponse(item);

        int tabCountAfter = ((com.google.android.material.tabs.TabLayout) activity.findViewById(R.id.tab_layout)).getTabCount();
        assertEquals(tabCount, tabCountAfter);
        org.junit.Assert.assertSame(adapterAfterFirstSuccess, ((ViewPager2) activity.findViewById(R.id.view_pager)).getAdapter());
    }

    @Test
    public void destroyedActivityCallback_isIgnored() {
        Intent intent = new Intent(Intent.ACTION_VIEW).setData(AppUtils.createItemUri("42"));
        ActivityController<ItemActivity> controller =
                Robolectric.buildActivity(ItemActivity.class, intent).create();
        ItemActivity activity = controller.get();
        ResponseListener<Item> listener = lastListener();
        controller.destroy();
        assertTrue(activity.isDestroyed());

        // No exception may escape; activity stays destroyed and item not bound.
        listener.onResponse(mockItem());
        listener.onError("boom");
        assertEquals(View.GONE, activity.findViewById(R.id.item_error).getVisibility());
        assertTrue(activity.isDestroyed());
        org.junit.Assert.assertNull(ReflectionHelpers.getField(activity, "mItem"));
    }
}
