package in.rahulja.materialhn.data;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.AnyThread;
import androidx.annotation.WorkerThread;

import java.io.File;
import java.io.IOException;

import javax.inject.Inject;

import in.rahulja.materialhn.annotation.Synthetic;
import io.reactivex.rxjava3.schedulers.Schedulers;
import okhttp3.Call;
import okio.ByteString;
import okhttp3.Callback;
import okhttp3.Request;
import okhttp3.Response;
import okio.BufferedSink;
import okio.Okio;

/**
 * A utility class for downloading files.
 */
public class FileDownloader {
    private Call.Factory mCallFactory;
    private final String mCacheDir;
    @Synthetic final Handler mMainHandler;

    /**
     * Constructs a new `FileDownloader`.
     *
     * @param context     the application context
     * @param callFactory the {@link Call.Factory} to use for creating network calls
     */
    @Inject
    public FileDownloader(Context context, Call.Factory callFactory) {
        mCacheDir = context.getCacheDir().getPath(); // don't need to keep a reference to context after this
        mCallFactory = callFactory;
        mMainHandler = new Handler(Looper.getMainLooper());
    }

    /**
     * Returns the canonical file only when {@code filePath} resolves inside the app
     * cache directory, the single place this downloader writes to. Used to keep the
     * PDF.js bridge from serving arbitrary files.
     *
     * @param context  any context of the app
     * @param filePath the path requested by the caller
     * @return the canonical file, or null when the path escapes the cache directory
     */
    public static File confineToCache(Context context, String filePath) {
        if (filePath == null) {
            return null;
        }
        try {
            File candidate = new File(filePath).getCanonicalFile();
            String root = context.getCacheDir().getCanonicalPath() + File.separator;
            return candidate.getPath().startsWith(root) ? candidate : null;
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Downloads a file from the given URL.
     *
     * @param url      the URL of the file to download
     * @param mimeType the MIME type of the file
     * @param callback the callback to be invoked when the download is complete
     */
    @AnyThread
    public void downloadFile(String url, String mimeType, FileDownloaderCallback callback) {
        Schedulers.io().scheduleDirect(() -> downloadFileOnWorker(url, mimeType, callback));
    }

    @WorkerThread
    private void downloadFileOnWorker(String url, String mimeType, FileDownloaderCallback callback) {
        Call call = null;
        File tempFile = null;
        try {
            String filename = ByteString.encodeUtf8(url).sha256().hex();
            final File outputFile = new File(mCacheDir, filename);
            if (outputFile.exists()) {
                mMainHandler.post(() -> callback.onSuccess(outputFile.getPath()));
                return;
            }

            tempFile = new File(mCacheDir, filename + ".tmp");
            final Request request = new Request.Builder().url(url)
                    .addHeader("Content-Type", mimeType)
                    .build();

            call = mCallFactory.newCall(request);
            final File downloadTempFile = tempFile;
            call.enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    downloadTempFile.delete();
                    mMainHandler.post(() -> callback.onFailure(call, e));
                }

                @Override
                public void onResponse(Call call, Response response) {
                    try {
                        if (!response.isSuccessful()) {
                            downloadTempFile.delete();
                            mMainHandler.post(() -> callback.onFailure(call, new IOException("HTTP " + response.code())));
                            return;
                        }
                        BufferedSink sink = Okio.buffer(Okio.sink(downloadTempFile));
                        sink.writeAll(response.body().source());
                        sink.close();
                        if (downloadTempFile.renameTo(outputFile)) {
                            mMainHandler.post(() -> callback.onSuccess(outputFile.getPath()));
                        } else {
                            downloadTempFile.delete();
                            mMainHandler.post(() -> callback.onFailure(call, new IOException("Failed to rename temp file")));
                        }
                    } catch (IOException e) {
                        downloadTempFile.delete();
                        mMainHandler.post(() -> callback.onFailure(call, e));
                    } finally {
                        if (response.body() != null) {
                            response.body().close();
                        }
                    }
                }
            });
        } catch (Exception e) {
            if (tempFile != null) {
                tempFile.delete();
            }
            final Call failedCall = call;
            mMainHandler.post(() -> callback.onFailure(failedCall, new IOException(e)));
        }
    }

    /**
     * A callback interface for receiving file download results.
     */
    public interface FileDownloaderCallback {
        /**
         * Called when the file download fails.
         *
         * @param call the {@link Call} that failed
         * @param e    the {@link IOException} that occurred
         */
        void onFailure(Call call, IOException e);

        /**
         * Called when the file is downloaded successfully.
         *
         * @param filePath the path to the downloaded file
         */
        void onSuccess(String filePath);
    }
}