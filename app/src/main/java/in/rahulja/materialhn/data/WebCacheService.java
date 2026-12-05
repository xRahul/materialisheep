/*
 * Copyright (c) 2016 Ha Duy Trung
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package in.rahulja.materialhn.data;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.text.TextUtils;
import android.webkit.WebView;
import androidx.annotation.Nullable;

import in.rahulja.materialhn.Preferences;
import in.rahulja.materialhn.widget.AdBlockWebViewClient;
import in.rahulja.materialhn.widget.CacheableWebView;

/**
 * A {@link Service} that caches web pages for offline viewing.
 */
public class WebCacheService extends Service {
    /**
     * An extra that contains the URL of the web page to cache.
     */
    static final String EXTRA_URL = "extra:url";

    private CacheableWebView mWebView;

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) { // restarted
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        String url = intent.getStringExtra(EXTRA_URL);
        if (TextUtils.isEmpty(url) || !(url.startsWith("http://") || url.startsWith("https://"))) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        mWebView = new CacheableWebView(this);
        mWebView.setWebViewClient(new AdBlockWebViewClient(Preferences.adBlockEnabled(this)));
        mWebView.setWebChromeClient(new CacheableWebView.ArchiveClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                super.onProgressChanged(view, newProgress);
                if (newProgress == 100) {
                    stopSelf(startId);
                }
            }
        });
        mWebView.loadUrl(url);
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mWebView != null) {
            mWebView.destroy();
            mWebView = null;
        }
    }
}