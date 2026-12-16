package in.rahulja.materialhn.data;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import io.reactivex.rxjava3.core.Observable;
import retrofit2.Response;

@RunWith(RobolectricTestRunner.class)
public class HackerNewsClientPerformanceTest {

    RestServiceFactory restServiceFactory;
    SessionManager sessionManager;
    FavoriteManager favoriteManager;
    HackerNewsClient.RestService restService;

    private HackerNewsClient client;

    @Before
    public void setUp() {
        restServiceFactory = mock(RestServiceFactory.class);
        sessionManager = mock(SessionManager.class);
        favoriteManager = mock(FavoriteManager.class);
        restService = mock(HackerNewsClient.RestService.class);
        when(restServiceFactory.rxEnabled(true)).thenReturn(restServiceFactory);
        when(restServiceFactory.create(anyString(), eq(HackerNewsClient.RestService.class))).thenReturn(restService);

        client = new HackerNewsClient(restServiceFactory, sessionManager, favoriteManager);
    }

    @Test
    public void testGetItemsPerformance() throws IOException {
        int delayMs = 100;
        int itemCount = 5;
        String[] ids = new String[itemCount];
        AtomicInteger inFlight = new AtomicInteger();
        AtomicInteger maxInFlight = new AtomicInteger();
        for (int i = 0; i < itemCount; i++) {
            ids[i] = String.valueOf(i);

            final long id = i;
            when(restService.itemRx(String.valueOf(i))).thenReturn(
                Observable.defer(() -> {
                    int current = inFlight.incrementAndGet();
                    maxInFlight.accumulateAndGet(current, Math::max);
                    return Observable.timer(delayMs, TimeUnit.MILLISECONDS)
                        .map(t -> new HackerNewsItem(id))
                        .doFinally(inFlight::decrementAndGet);
                })
            );
        }

        Item[] items = client.getItems(ids, ItemManager.MODE_DEFAULT);

        assertEquals(itemCount, items.length);
        assertEquals("getItems should fetch items concurrently", itemCount, maxInFlight.get());
        assertEquals("all in-flight fetches should be finished", 0, inFlight.get());
    }
}
