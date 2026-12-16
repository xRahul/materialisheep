package in.rahulja.materialhn.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import io.reactivex.rxjava3.core.Observable;
import java.io.IOException;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class HackerNewsClientErrorTest {

  @Mock RestServiceFactory restServiceFactory;
  @Mock SessionManager sessionManager;
  @Mock FavoriteManager favoriteManager;
  @Mock HackerNewsClient.RestService restService;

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

    RuntimeException thrown =
        assertThrows(
            RuntimeException.class,
            () -> client.getStories(ItemManager.TOP_FETCH_MODE, ItemManager.MODE_DEFAULT));

    assertTrue(
        "cause chain must contain IOException, was: " + thrown,
        causeChainContains(thrown, IOException.class));
  }

  @Test
  public void hnAllFeedsError_preserveIOExceptionCause() {
    when(restService.newStoriesRx()).thenReturn(Observable.error(new IOException("new")));
    when(restService.showStoriesRx()).thenReturn(Observable.error(new IOException("show")));
    when(restService.askStoriesRx()).thenReturn(Observable.error(new IOException("ask")));
    when(restService.jobStoriesRx()).thenReturn(Observable.error(new IOException("jobs")));
    when(restService.bestStoriesRx()).thenReturn(Observable.error(new IOException("best")));

    for (String filter :
        new String[] {
          ItemManager.NEW_FETCH_MODE,
          ItemManager.SHOW_FETCH_MODE,
          ItemManager.ASK_FETCH_MODE,
          ItemManager.JOBS_FETCH_MODE,
          ItemManager.BEST_FETCH_MODE
        }) {
      RuntimeException thrown =
          assertThrows(
              RuntimeException.class, () -> client.getStories(filter, ItemManager.MODE_DEFAULT));
      assertTrue(
          filter + " must preserve IOException cause",
          causeChainContains(thrown, IOException.class));
    }
  }

  @Test
  public void hnNetworkFeed_usesNetworkEndpoint() {
    int[] networkOnly = {11, 12};
    when(restService.networkTopStoriesRx()).thenReturn(Observable.just(networkOnly));

    Item[] items = client.getStories(ItemManager.TOP_FETCH_MODE, ItemManager.MODE_NETWORK);

    assertEquals(2, items.length);
    assertEquals(11, items[0].getLongId());
    assertEquals(12, items[1].getLongId());
  }

  @Test
  public void hnSingleItemError_returnsNull() {
    when(restService.itemRx("1")).thenReturn(Observable.error(new IOException("offline")));

    assertNull(client.getItem("1", ItemManager.MODE_DEFAULT));
  }

  @Test
  public void hnItemBatchError_preservesPositionsAndDoesNotFailWholeBatch() {
    when(restService.itemRx("1")).thenReturn(Observable.just(new HackerNewsItem(1)));
    when(restService.itemRx("2")).thenReturn(Observable.error(new IOException("offline")));
    when(restService.itemRx("3")).thenReturn(Observable.just(new HackerNewsItem(3)));

    Item[] items = client.getItems(new String[] {"1", "2", "3"}, ItemManager.MODE_DEFAULT);

    assertEquals(3, items.length);
    assertEquals(1, items[0].getLongId());
    assertNull(items[1]);
    assertEquals(3, items[2].getLongId());
  }

  @Test
  public void hnNullItemBatch_returnsEmptyArray() {
    assertEquals(0, client.getItems(null, ItemManager.MODE_DEFAULT).length);
  }

  @Test
  public void hnFeedSuccess_returnsItemsWithIds() {
    when(restService.topStoriesRx()).thenReturn(Observable.just(new int[] {1, 2}));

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
