package in.rahulja.materialhn.widget;

import java.util.HashSet;
import java.util.Set;

/** Mutable paging/load bookkeeping for the story list adapter. */
final class StoryLoadState {

    final Set<String> mPendingIds = new HashSet<>();
    int mItemsGeneration;
    int mDetailRequestsInFlight;
    boolean mDetailErrorPending;

    void resetForNewItems() {
        mItemsGeneration++;
        mPendingIds.clear();
        mDetailErrorPending = false;
    }

    boolean hasPending() {
        return !mPendingIds.isEmpty();
    }

    void queue(String id) {
        mPendingIds.add(id);
    }

    String[] drainPending() {
        String[] ids = mPendingIds.toArray(new String[0]);
        mPendingIds.clear();
        return ids;
    }

    void requestStarted() {
        mDetailRequestsInFlight++;
    }

    void requestTerminal() {
        if (mDetailRequestsInFlight > 0) {
            mDetailRequestsInFlight--;
        }
    }

    boolean isTerminal() {
        return mDetailRequestsInFlight == 0 && mPendingIds.isEmpty();
    }

    int generation() {
        return mItemsGeneration;
    }

    boolean isCurrent(int generation) {
        return generation == mItemsGeneration;
    }
}
