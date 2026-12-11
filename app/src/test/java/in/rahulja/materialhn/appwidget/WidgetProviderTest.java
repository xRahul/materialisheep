package in.rahulja.materialhn.appwidget;
import static org.junit.Assert.assertEquals;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {31, 34})
public class WidgetProviderTest {
    @Test
    public void runSafely_workThrows_completionExactlyOnce() {
        AtomicInteger completions = new AtomicInteger();
        // Must not escape an exception; completion runs exactly once.
        WidgetProvider.runSafely(
            () -> {
                throw new RuntimeException("boom");
            },
            completions::incrementAndGet);
        assertEquals(1, completions.get());
    }
    @Test
    public void runSafely_workSucceeds_completionExactlyOnce() {
        AtomicInteger completions = new AtomicInteger();
        AtomicInteger workRuns = new AtomicInteger();
        WidgetProvider.runSafely(workRuns::incrementAndGet, completions::incrementAndGet);
        assertEquals(1, workRuns.get());
        assertEquals(1, completions.get());
    }
    @Test
    public void providerWorker_actionThrows_finishesExactlyOnce() {
        // Mirrors the provider worker body: runSafely(action, pendingResult::finish).
        // runSafely is the tested seam for every provider async path.
        AtomicInteger finishes = new AtomicInteger();
        WidgetProvider.runSafely(
            () -> {
                throw new RuntimeException("widget action failed");
            },
            finishes::incrementAndGet);
        assertEquals(1, finishes.get());
    }
}
