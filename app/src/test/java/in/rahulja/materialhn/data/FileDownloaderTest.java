package in.rahulja.materialhn.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;
import androidx.test.core.app.ApplicationProvider;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.ByteString;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class FileDownloaderTest {

  private static final String URL = "https://example.com/file.pdf";

  private Context context;
  private Call.Factory callFactory;
  private FileDownloader downloader;

  @Before
  public void setUp() {
    context = ApplicationProvider.getApplicationContext();
    callFactory = mock(Call.Factory.class);
    downloader = new FileDownloader(context, callFactory);
  }

  private static void awaitCallback(Runnable condition, String description) {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    while (true) {
      shadowOf(Looper.getMainLooper()).idle();
      try {
        condition.run();
        return;
      } catch (AssertionError notYet) {
        if (System.nanoTime() > deadline) {
          throw new AssertionError("Timed out waiting for " + description, notYet);
        }
      }
      try {
        Thread.sleep(10);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        fail("interrupted");
      }
    }
  }

  private File cachedFileForUrl() {
    return new File(context.getCacheDir(), ByteString.encodeUtf8(URL).sha256().hex());
  }

  @Test
  public void confineToCache_acceptsPathInsideCacheOnly() {
    File inside = new File(context.getCacheDir(), "nested/file.pdf");
    assertEquals(
        inside.getAbsoluteFile(), FileDownloader.confineToCache(context, inside.getPath()));

    assertNull(FileDownloader.confineToCache(context, null));
    assertNull(FileDownloader.confineToCache(context, "/etc/passwd"));
    assertNull(
        FileDownloader.confineToCache(
            context, new File(context.getCacheDir(), "../outside.pdf").getPath()));
    assertNull(
        FileDownloader.confineToCache(context, context.getCacheDir().getPath() + "-evil/file.pdf"));
  }

  @Test
  public void confineToCache_rejectsSymlinkEscape() throws IOException {
    File outside = new File(context.getCacheDir().getParentFile(), "outside-secret.pdf");
    Files.write(outside.toPath(), "secret".getBytes(StandardCharsets.UTF_8));
    File link = new File(context.getCacheDir(), "link.pdf");
    Files.deleteIfExists(link.toPath());
    try {
      Files.createSymbolicLink(link.toPath(), outside.toPath());
    } catch (UnsupportedOperationException | IOException e) {
      return; // filesystem cannot represent symlinks in this environment
    }
    assertNull(FileDownloader.confineToCache(context, link.getPath()));
  }

  @Test
  public void existingCacheEntry_succeedsWithoutNetwork() throws IOException {
    File cached = cachedFileForUrl();
    cached.getParentFile().mkdirs();
    Files.write(cached.toPath(), "cached".getBytes(StandardCharsets.UTF_8));
    AtomicReference<String> path = new AtomicReference<>();
    AtomicReference<IOException> error = new AtomicReference<>();

    downloader.downloadFile(
        URL,
        "application/pdf",
        new FileDownloader.FileDownloaderCallback() {
          @Override
          public void onFailure(Call call, IOException e) {
            error.set(e);
          }

          @Override
          public void onSuccess(String filePath) {
            path.set(filePath);
          }
        });

    awaitCallback(() -> assertNotNull(path.get()), "cache hit callback");
    assertNull(error.get());
    assertEquals(cached.getCanonicalPath(), path.get());
    verify(callFactory, never()).newCall(any());
  }

  @Test
  public void httpError_postsFailureWithStatusCode() {
    Request request = new Request.Builder().url(URL).build();
    Response response =
        new Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(404)
            .message("Not Found")
            .build();
    Call call = mock(Call.class);
    doAnswer(
            invocation -> {
              okhttp3.Callback callback = invocation.getArgument(0);
              callback.onResponse(call, response);
              return null;
            })
        .when(call)
        .enqueue(any());
    when(callFactory.newCall(any())).thenReturn(call);
    AtomicReference<String> path = new AtomicReference<>();
    AtomicReference<IOException> error = new AtomicReference<>();

    downloader.downloadFile(
        URL,
        "application/pdf",
        new FileDownloader.FileDownloaderCallback() {
          @Override
          public void onFailure(Call call, IOException e) {
            error.set(e);
          }

          @Override
          public void onSuccess(String filePath) {
            path.set(filePath);
          }
        });

    awaitCallback(() -> assertNotNull(error.get()), "HTTP failure callback");
    assertNull(path.get());
    assertTrue(error.get().getMessage().contains("404"));
  }

  @Test
  public void successfulDownload_writesIntoCache() throws IOException {
    Request request = new Request.Builder().url(URL).build();
    Response response =
        new Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(ResponseBody.create("%PDF-1.4 test", MediaType.parse("application/pdf")))
            .build();
    Call call = mock(Call.class);
    doAnswer(
            invocation -> {
              okhttp3.Callback callback = invocation.getArgument(0);
              callback.onResponse(call, response);
              return null;
            })
        .when(call)
        .enqueue(any());
    when(callFactory.newCall(any())).thenReturn(call);
    AtomicReference<String> path = new AtomicReference<>();
    AtomicReference<IOException> error = new AtomicReference<>();

    downloader.downloadFile(
        URL,
        "application/pdf",
        new FileDownloader.FileDownloaderCallback() {
          @Override
          public void onFailure(Call call, IOException e) {
            error.set(e);
          }

          @Override
          public void onSuccess(String filePath) {
            path.set(filePath);
          }
        });

    awaitCallback(() -> assertNotNull(path.get()), "download success callback");
    assertNull(error.get());
    File downloaded = new File(path.get());
    assertTrue(downloaded.isFile());
    assertEquals(cachedFileForUrl().getAbsoluteFile(), downloaded.getAbsoluteFile());
    assertEquals(downloaded.getCanonicalFile(), FileDownloader.confineToCache(context, path.get()));
  }
}
