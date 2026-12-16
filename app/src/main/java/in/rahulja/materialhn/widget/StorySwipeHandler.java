package in.rahulja.materialhn.widget;

import android.view.HapticFeedbackConstants;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;
import in.rahulja.materialhn.Preferences;
import in.rahulja.materialhn.data.Item;

/** Swipe direction calculation and swipe action dispatch for the story list. */
final class StorySwipeHandler {

    interface Host {
        @Nullable Item getItem(int position);

        void notifyItemChanged(int position);

        void notifyItemChanged(int position, Object payload);

        void toggleSave(Item story);

        void refresh(Item story, RecyclerView.ViewHolder holder);

        void vote(Item story, RecyclerView.ViewHolder holder);

        void share(Item story);
    }

    private final Host mHost;

    StorySwipeHandler(Host host) {
        mHost = host;
    }

    int getSwipeDirs(
            int baseSwipeDirs,
            RecyclerView.ViewHolder viewHolder,
            StoryRecyclerViewAdapter.ItemTouchHelperCallback callback) {
        return getSwipeDirs(baseSwipeDirs, viewHolder.getBindingAdapterPosition(), callback);
    }

    int getSwipeDirs(
            int baseSwipeDirs,
            int position,
            StoryRecyclerViewAdapter.ItemTouchHelperCallback callback) {
        if (baseSwipeDirs == 0 || position == RecyclerView.NO_POSITION) {
            return 0;
        }
        Item item = mHost.getItem(position);
        if (item == null) {
            return 0;
        }
        callback.mSaved = item.isFavorite();
        return checkSwipeDir(0, ItemTouchHelper.LEFT, callback.getLeftSwipeAction(), item)
                | checkSwipeDir(0, ItemTouchHelper.RIGHT, callback.getRightSwipeAction(), item);
    }

    void onSwiped(
            RecyclerView.ViewHolder viewHolder,
            int direction,
            StoryRecyclerViewAdapter.ItemTouchHelperCallback callback) {
        onSwiped(viewHolder, viewHolder.getBindingAdapterPosition(), direction, callback);
    }

    void onSwiped(
            RecyclerView.ViewHolder viewHolder,
            int position,
            int direction,
            StoryRecyclerViewAdapter.ItemTouchHelperCallback callback) {
        viewHolder.itemView.performHapticFeedback(HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE);
        Preferences.SwipeAction action =
                direction == ItemTouchHelper.LEFT
                        ? callback.getLeftSwipeAction()
                        : callback.getRightSwipeAction();
        if (position == RecyclerView.NO_POSITION) {
            return;
        }
        Item item = mHost.getItem(position);
        if (item == null) {
            return;
        }
        switch (action) {
            case Save:
                mHost.toggleSave(item);
                break;
            case Refresh:
                mHost.refresh(item, viewHolder);
                break;
            case Vote:
                mHost.notifyItemChanged(position);
                mHost.vote(item, viewHolder);
                break;
            case Share:
                mHost.notifyItemChanged(position);
                mHost.share(item);
                break;
            default:
                break;
        }
    }

    private int checkSwipeDir(
            int swipeDirs, int swipeDir, Preferences.SwipeAction action, Item item) {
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
}
