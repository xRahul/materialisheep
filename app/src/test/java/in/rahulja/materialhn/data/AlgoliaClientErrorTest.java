package in.rahulja.materialhn.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.robolectric.RobolectricTestRunner;

import java.io.IOException;

import io.reactivex.rxjava3.schedulers.Schedulers;
import okhttp3.MediaType;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;

@RunWith(RobolectricTestRunner.class)
public class AlgoliaClientErrorTest {

    @Mock
    RestServiceFactory restServiceFactory;
    @Mock
    AlgoliaClient.RestService restService;
    @Mock
    Call<AlgoliaClient.AlgoliaHits> call;

    private AlgoliaClient client;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        when(restServiceFactory.rxEnabled(true)).thenReturn(restServiceFactory);
        when(restServiceFactory.create(anyString(), eq(AlgoliaClient.RestService.class)))
                .thenReturn(restService);
        when(restService.searchByDate(any(), any())).thenReturn(call);
        when(restService.search(any(), any())).thenReturn(call);

        client = new AlgoliaClient(
                restServiceFactory, mock(ItemManager.class), Schedulers.trampoline());
    }

    @Test
    public void algoliaFeedError_isNotConvertedToEmptySuccess() throws IOException {
        IOException offline = new IOException("offline");
        when(call.execute()).thenThrow(offline);

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> client.getStories("query", ItemManager.MODE_DEFAULT));

        assertEquals(offline, thrown.getCause());
    }

    @Test
    public void algoliaHttpError_throwsWithStatusCode() throws IOException {
        when(call.execute()).thenReturn(Response.error(503,
                ResponseBody.create("{}", MediaType.parse("application/json"))));

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> client.getStories("query", ItemManager.MODE_DEFAULT));

        assertTrue("message must contain 503, was: " + thrown.getMessage(),
                thrown.getMessage() != null && thrown.getMessage().contains("503"));
    }

    @Test
    public void algoliaNullBody_throwsEmptyBodyMessage() throws IOException {
        when(call.execute()).thenReturn(Response.success(null));

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> client.getStories("query", ItemManager.MODE_DEFAULT));

        assertTrue("message must mention empty body, was: " + thrown.getMessage(),
                thrown.getMessage() != null && thrown.getMessage().contains("empty body"));
        assertTrue("message must not misreport HTTP status, was: " + thrown.getMessage(),
                thrown.getMessage() == null || !thrown.getMessage().contains("HTTP 200"));
    }

    @Test
    public void algoliaRealZeroHits_staysEmptySuccess() throws IOException {
        AlgoliaClient.AlgoliaHits hits = new AlgoliaClient.AlgoliaHits();
        hits.hits = new AlgoliaClient.Hit[0];
        when(call.execute()).thenReturn(Response.success(hits));

        Item[] items = client.getStories("query", ItemManager.MODE_DEFAULT);

        assertEquals(0, items.length);
    }
}
