package in.rahulja.materialhn.widget;

import in.rahulja.materialhn.data.FileDownloader;
import java.io.IOException;
import okhttp3.Call;

/** Downloads a PDF article to a local file for the bundled pdf.js viewer. */
public final class PdfOpener {

    private static final String PDF_MIME_TYPE = "application/pdf";

    public interface Callback {
        void onFileReady(String filePath);

        void onFailure();
    }

    private final FileDownloader mDownloader;

    public PdfOpener(FileDownloader downloader) {
        mDownloader = downloader;
    }

    public void open(String url, Callback callback) {
        mDownloader.downloadFile(
                url,
                PDF_MIME_TYPE,
                new FileDownloader.FileDownloaderCallback() {
                    @Override
                    public void onFailure(Call call, IOException e) {
                        callback.onFailure();
                    }

                    @Override
                    public void onSuccess(String filePath) {
                        callback.onFileReady(filePath);
                    }
                });
    }
}
