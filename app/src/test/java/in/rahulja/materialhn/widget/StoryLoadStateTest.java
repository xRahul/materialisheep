package in.rahulja.materialhn.widget;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StoryLoadStateTest {

    @Test
    public void pendingIdsDrainAndResetAreIsolatedByGeneration() {
        StoryLoadState state = new StoryLoadState();
        int firstGeneration = state.generation();
        state.queue("1");
        state.queue("2");
        assertTrue(state.hasPending());

        state.resetForNewItems();
        assertFalse(state.hasPending());
        assertFalse(state.isCurrent(firstGeneration));
        assertTrue(state.isCurrent(state.generation()));

        state.queue("3");
        state.queue("3");
        assertTrue(state.hasPending());
        assertArrayEquals(new String[] {"3"}, state.drainPending());
        assertFalse(state.hasPending());
    }

    @Test
    public void requestAccountingAndErrorPending() {
        StoryLoadState state = new StoryLoadState();
        assertTrue(state.isTerminal());

        state.requestStarted();
        state.requestStarted();
        assertEquals(2, state.mDetailRequestsInFlight);
        assertFalse(state.isTerminal());

        state.requestTerminal();
        assertEquals(1, state.mDetailRequestsInFlight);
        state.requestTerminal();
        state.requestTerminal();
        assertEquals(0, state.mDetailRequestsInFlight);
        assertTrue(state.isTerminal());

        state.mDetailErrorPending = true;
        state.resetForNewItems();
        assertFalse(state.mDetailErrorPending);
    }
}
