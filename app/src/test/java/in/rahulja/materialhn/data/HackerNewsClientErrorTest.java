package in.rahulja.materialhn.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.robolectric.RobolectricTestRunner;

import java.io.IOException;

import io.reactivex.rxjava3.core.Observable;

@RunWith(RobolectricTestRunner.class)
public class HackerNewsClientErrorTest {

    @Mock
    RestServiceFactory restServiceFactory;
    @Mock
    SessionManager sessionManager;
    @Mock
    FavoriteManager favoriteManager;
    @Mock
    HackerNewsClient.RestService restService;

    private HackerNewsClient client;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        when(restServiceFactory.rxEnabled(true)).thenReturn(restServiceFactory);
        when(restServiceFactory.create(anyString(), eq(HackerNewsClient.RestService.class)))
                .thenReturn(restService);

        client = new HackerNewsClient(restServiceFactory, sessionManager, favoriteManager);
    }

    @Test
    public void hnFeedError_isNotConvertedToEmptySuccess() {
        when(restService.topStoriesRx()).thenReturn(Observable.error(new IOException("offline")));

        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> client.getStories(ItemManager.TOP_FETCH_MODE, ItemManager.MODE_DEFAULT));

        assertTrue("cause chain must contain IOException, was: " + thrown,
                causeChainContains(thrown, IOException.class));
    }

    @Test
    public void hnFeedSuccess_returnsItemsWithIds() {
        when(restService.topStoriesRx()).thenReturn(Observable.just(new int[]{1, 2}));

        Item[] items = client.getStories(ItemManager.TOP_FETCH_MODE, ItemManager.MODE_DEFAULT);

        assertEquals(2, items.length);
        assertEquals(1, items[0].getLongId());
        assertEquals(2, items[1].getLongId());
        assertEquals("1", items[0].getId());
        assertEquals("2", items[1].getId());
    }

    @Test
    public void hnFeedRealEmpty_staysEmptySuccess() {
        when(restService.topStoriesRx()).thenReturn(Observable.just(new int[0]));

        Item[] items = client.getStories(ItemManager.TOP_FETCH_MODE, ItemManager.MODE_DEFAULT);

        assertEquals(0, items.length);
    }

    private boolean causeChainContains(Throwable throwable, Class<? extends Throwable> type) {
        for (Throwable t = throwable; t != null; t = t.getCause()) {
            if (type.isInstance(t)) {
                return true;
            }
        }
        return false;
    }
}
