package in.rahulja.materialhn.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import androidx.test.core.app.ApplicationProvider;
import in.rahulja.materialhn.R;
import in.rahulja.materialhn.data.FileDownloader;
import java.io.IOException;
import okhttp3.Call;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class WebFragmentCollaboratorsTest {

    @Test
    public void webMenuActionsHandlesFontAndReadability() {
        WebMenuActions.Host host = mock(WebMenuActions.Host.class);
        WebMenuActions actions = new WebMenuActions(host);
        MenuItem item = mock(MenuItem.class);

        when(item.getItemId()).thenReturn(R.id.menu_font_options);
        assertTrue(actions.handle(item));
        verify(host).showFontPreferences();

        when(item.getItemId()).thenReturn(R.id.menu_readability);
        assertTrue(actions.handle(item));
        verify(host).toggleReadability();

        when(item.getItemId()).thenReturn(R.id.menu_zoom_in);
        assertFalse(actions.handle(item));
    }

    @Test
    public void pdfOpenerDelegatesDownloadCallbacks() {
        FileDownloader downloader = mock(FileDownloader.class);
        PdfOpener.Callback callback = mock(PdfOpener.Callback.class);
        ArgumentCaptor<FileDownloader.FileDownloaderCallback> captor =
                ArgumentCaptor.forClass(FileDownloader.FileDownloaderCallback.class);

        new PdfOpener(downloader).open("https://example.com/file.pdf", callback);
        verify(downloader).downloadFile(eq("https://example.com/file.pdf"), eq("application/pdf"), captor.capture());

        captor.getValue().onSuccess("/tmp/file.pdf");
        verify(callback).onFileReady("/tmp/file.pdf");

        captor.getValue().onFailure(mock(Call.class), new IOException("boom"));
        verify(callback).onFailure();
    }

    @Test
    public void webFindInPageFindsQueryAndResets() {
        Context context = ApplicationProvider.getApplicationContext();
        EditText editText = new EditText(context);
        View next = new View(context);
        next.setEnabled(true);
        MaterialWebView webView = mock(MaterialWebView.class);
        WebFindInPage helper = new WebFindInPage(editText, next);
        assertFalse(next.isEnabled());

        helper.find(webView, null);
        verifyNoInteractions(webView);

        editText.setText("  query  ");
        helper.find(webView, null);
        verify(webView).setFindListener(any());
        verify(webView).findAllAsync("query");

        next.setEnabled(true);
        editText.setText("draft");
        helper.reset(null, webView);
        assertEquals("", editText.getText().toString());
        assertFalse(next.isEnabled());
        verify(webView).clearMatches();
    }
}
