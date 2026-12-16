package in.rahulja.materialhn.widget;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.view.View;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;
import in.rahulja.materialhn.Preferences;
import in.rahulja.materialhn.data.Item;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class StorySwipeHandlerTest {

    private static class TestCallback extends StoryRecyclerViewAdapter.ItemTouchHelperCallback {
        TestCallback(Context context, Preferences.SwipeAction left, Preferences.SwipeAction right) {
            super(context, new Preferences.SwipeAction[] {left, right});
        }

        @Override
        public void onSwiped(RecyclerView.ViewHolder viewHolder, int direction) {
        }
    }

    @Test
    public void voteSwipeDisabledForVotedAndPendingItems() {
        Context context = ApplicationProvider.getApplicationContext();
        Item item = mock(Item.class);
        StorySwipeHandler.Host host = mock(StorySwipeHandler.Host.class);
        when(host.getItem(0)).thenReturn(item);
        StorySwipeHandler handler = new StorySwipeHandler(host);
        TestCallback callback =
                new TestCallback(
                        context, Preferences.SwipeAction.Vote, Preferences.SwipeAction.Vote);

        when(item.isPendingVoted()).thenReturn(true);
        assertEquals(0, handler.getSwipeDirs(1, 0, callback));

        when(item.isPendingVoted()).thenReturn(false);
        when(item.isVoted()).thenReturn(true);
        assertEquals(0, handler.getSwipeDirs(1, 0, callback));

        when(item.isVoted()).thenReturn(false);
        assertEquals(
                ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT,
                handler.getSwipeDirs(1, 0, callback));
        verify(host, org.mockito.Mockito.times(3)).getItem(0);
    }

    @Test
    public void zeroBaseDirsAndUnknownPositionDoNotSwipe() {
        Context context = ApplicationProvider.getApplicationContext();
        StorySwipeHandler.Host host = mock(StorySwipeHandler.Host.class);
        StorySwipeHandler handler = new StorySwipeHandler(host);
        TestCallback callback =
                new TestCallback(
                        context, Preferences.SwipeAction.Save, Preferences.SwipeAction.Vote);

        assertEquals(0, handler.getSwipeDirs(0, 0, callback));
        assertEquals(0, handler.getSwipeDirs(1, RecyclerView.NO_POSITION, callback));
        verifyNoInteractions(host);
    }

    @Test
    public void onSwipedDispatchesSaveRefreshVoteAndShare() {
        Context context = ApplicationProvider.getApplicationContext();
        Item item = mock(Item.class);
        StorySwipeHandler.Host host = mock(StorySwipeHandler.Host.class);
        when(host.getItem(0)).thenReturn(item);
        StorySwipeHandler handler = new StorySwipeHandler(host);
        RecyclerView.ViewHolder holder = new RecyclerView.ViewHolder(new View(context)) {};

        TestCallback saveRefresh =
                new TestCallback(
                        context, Preferences.SwipeAction.Save, Preferences.SwipeAction.Refresh);
        handler.onSwiped(holder, 0, ItemTouchHelper.LEFT, saveRefresh);
        verify(host).toggleSave(item);
        handler.onSwiped(holder, 0, ItemTouchHelper.RIGHT, saveRefresh);
        verify(host).refresh(item, holder);

        TestCallback voteShare =
                new TestCallback(
                        context, Preferences.SwipeAction.Vote, Preferences.SwipeAction.Share);
        handler.onSwiped(holder, 0, ItemTouchHelper.LEFT, voteShare);
        verify(host).notifyItemChanged(0);
        verify(host).vote(item, holder);

        handler.onSwiped(holder, 0, ItemTouchHelper.RIGHT, voteShare);
        verify(host, org.mockito.Mockito.times(2)).notifyItemChanged(0);
        verify(host).share(item);
    }
}
