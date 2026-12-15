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

package in.rahulja.materialhn.widget;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebViewClient;
import in.rahulja.materialhn.annotation.Synthetic;

public class MaterialWebView extends android.webkit.WebView {
  static final String BLANK = "about:blank";
  static final String FILE = "file:///";
  private final HistoryWebViewClient mClient = new HistoryWebViewClient();
  boolean mBlockForwardSwipe;
  @Synthetic boolean mClearHistoryOnCommit;
  @Synthetic String mPendingUrl;
  private final int mTouchSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
  private float mDownX, mDownY;
  private int mActivePointerId = -1;

  public MaterialWebView(Context context) {
    this(context, null);
  }

  public MaterialWebView(Context context, AttributeSet attrs) {
    this(context, attrs, 0);
  }

  public MaterialWebView(Context context, AttributeSet attrs, int defStyleAttr) {
    super(context, attrs, defStyleAttr);
    super.setWebViewClient(mClient);
  }

  @Override
  public void setWebViewClient(WebViewClient client) {
    mClient.wrap(client);
  }

  @Override
  public boolean canGoBack() {
    return !mClearHistoryOnCommit && super.canGoBack();
  }

  /** Blocks pager swipe toward the next page (article is the last page). */
  public void setBlockForwardSwipe(boolean block) {
    mBlockForwardSwipe = block;
  }

  public void reloadUrl(String url) {
    if (getProgress() < 100) {
      stopLoading(); // this fires onPageFinished for the current URL
    }
    mClearHistoryOnCommit = true;
    mPendingUrl = url;
    loadUrl(url);
  }

  public void reloadHtml(String html) {
    stopLoading();
    mClearHistoryOnCommit = true;
    mPendingUrl = FILE;
    loadDataWithBaseURL(FILE, html, "text/html", "UTF-8", null);
  }

  @SuppressLint("ClickableViewAccessibility") // the WebView handles clicks itself
  @Override
  public boolean onTouchEvent(MotionEvent event) {
    ViewParent parent = getParent();
    switch (event.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        mActivePointerId = event.getPointerId(0);
        mDownX = event.getX();
        mDownY = event.getY();
        // ViewPager2 intercepts on the same event once slop is passed, so a
        // pannable page must claim the gesture before that happens.
        if (parent != null) {
          parent.requestDisallowInterceptTouchEvent(
              canScrollHorizontally(-1) || canScrollHorizontally(1) || mBlockForwardSwipe);
        }
        break;
      case MotionEvent.ACTION_POINTER_DOWN:
        // Any multi-finger gesture must keep the gesture from the pager.
        if (parent != null) {
          parent.requestDisallowInterceptTouchEvent(true);
        }
        break;
      case MotionEvent.ACTION_POINTER_UP:
        // If the tracked finger lifts, re-base on a remaining finger so later
        // dx/dy are measured from its current position, not the stale DOWN.
        // (The POINTER_UP event still carries every finger, incl. the lifter.
        // For 3+ fingers this picks the first remaining one; moves stay
        // skipped until a single finger remains anyway.)
        int upIndex = event.getActionIndex();
        if (event.getPointerId(upIndex) == mActivePointerId) {
          for (int i = 0; i < event.getPointerCount(); i++) {
            if (i != upIndex) {
              mActivePointerId = event.getPointerId(i);
              mDownX = event.getX(i);
              mDownY = event.getY(i);
              break;
            }
          }
        }
        break;
      case MotionEvent.ACTION_MOVE:
        // Multi-touch moves skip evaluation; disallow state persists from
        // ACTION_DOWN / ACTION_POINTER_DOWN.
        if (mActivePointerId < 0 && event.getPointerCount() > 0) {
          // MOVE without a preceding DOWN in this view: adopt this finger
          // as the origin instead of evaluating against stale coordinates.
          mActivePointerId = event.getPointerId(0);
          mDownX = event.getX(0);
          mDownY = event.getY(0);
        }
        int pointerIndex = event.findPointerIndex(mActivePointerId);
        if (parent != null && event.getPointerCount() == 1 && pointerIndex >= 0) {
          float dx = event.getX(pointerIndex) - mDownX;
          float dy = event.getY(pointerIndex) - mDownY;
          if (GestureIntent.claimsHorizontal(
              dx, dy, canScrollHorizontally(-1), canScrollHorizontally(1), mTouchSlop)) {
            parent.requestDisallowInterceptTouchEvent(true);
          } else if (GestureIntent.swipeTowardPreviousPage(dx, dy, mTouchSlop)) {
            // Release on every page: symmetric with the unconditional
            // ACTION_POINTER_DOWN claim, so a post-pinch toward-previous
            // move can still switch tabs. Only the reclaim below is
            // restricted to the blocked-forward (article) page.
            parent.requestDisallowInterceptTouchEvent(false);
          } else if (mBlockForwardSwipe) {
            // Keep/reclaim the claim on every other move: DOWN already claimed
            // it, and after an earlier release this reclaims for the rest of
            // the gesture so the pager cannot steal a later vertical move.
            parent.requestDisallowInterceptTouchEvent(true);
          }
        }
        break;
      case MotionEvent.ACTION_UP:
      case MotionEvent.ACTION_CANCEL:
        mActivePointerId = -1;
        if (parent != null) {
          parent.requestDisallowInterceptTouchEvent(false);
        }
        break;
      default:
        break;
    }
    return super.onTouchEvent(event);
  }

  protected WebResourceResponse interceptRequest(WebResourceRequest request) {
    return null;
  }

  static class HistoryWebViewClient extends WebViewClient {
    private static final String TAG = "MaterialWebView";
    private static final java.util.Set<String> EXTERNAL_SCHEMES =
        new java.util.HashSet<>(
            java.util.Arrays.asList("mailto", "tel", "market", "sms"));

    private WebViewClient mClient;

    /**
     * True when a URL may be opened from page content. http and https load in the
     * WebView; mailto, tel, sms, market and this app's own scheme are handed to the
     * system. Everything else (javascript:, file:, content:, intent:, data:) is
     * dropped, so a page cannot reach local storage or launch arbitrary intents.
     */
    static boolean isAllowedNavigation(String url) {
      if (TextUtils.isEmpty(url)) {
        return false;
      }
      android.net.Uri uri = android.net.Uri.parse(url);
      String scheme = uri.getScheme();
      if (scheme == null) {
        return false;
      }
      scheme = scheme.toLowerCase(java.util.Locale.ROOT);
      return "http".equals(scheme)
          || "https".equals(scheme)
          || EXTERNAL_SCHEMES.contains(scheme)
          || scheme.equals(in.rahulja.materialhn.BuildConfig.APPLICATION_ID);
    }

    private static boolean handleNavigation(android.webkit.WebView view, String url) {
      if (TextUtils.isEmpty(url)) {
        return true;
      }
      android.net.Uri uri = android.net.Uri.parse(url);
      String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(java.util.Locale.ROOT);
      if ("http".equals(scheme) || "https".equals(scheme)) {
        return false;
      }
      if (!isAllowedNavigation(url)) {
        android.util.Log.w(TAG, "Blocked navigation to scheme: " + scheme);
        return true;
      }
      android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_VIEW, uri);
      try {
        view.getContext().startActivity(intent);
      } catch (android.content.ActivityNotFoundException ignored) {
        // No handler installed; nothing else to do.
      }
      return true;
    }

    @Override
    public boolean shouldOverrideUrlLoading(android.webkit.WebView view, String url) {
      if (handleNavigation(view, url)) {
        return true;
      }
      return mClient != null && mClient.shouldOverrideUrlLoading(view, url);
    }

    @Override
    public boolean onRenderProcessGone(
        android.webkit.WebView view, android.webkit.RenderProcessGoneDetail detail) {
      if (mClient != null) {
        return mClient.onRenderProcessGone(view, detail);
      }
      return super.onRenderProcessGone(view, detail);
    }

    @Override
    public boolean shouldOverrideUrlLoading(
        android.webkit.WebView view, WebResourceRequest request) {
      if (request.isForMainFrame() && "GET".equalsIgnoreCase(request.getMethod())) {
        String url = request.getUrl().toString();
        String upgraded = ArticleUrlPolicy.upgradeToHttps(url);
        if (upgraded != null && !upgraded.equals(url)) {
          view.loadUrl(upgraded);
          return true;
        }
      }
      if (handleNavigation(view, request.getUrl().toString())) {
        return true;
      }
      return mClient != null && mClient.shouldOverrideUrlLoading(view, request);
    }

    @Override
    public void onPageStarted(android.webkit.WebView view, String url, Bitmap favicon) {
      super.onPageStarted(view, url, favicon);
      view.pageUp(true);
      if (mClient != null) {
        mClient.onPageStarted(view, url, favicon);
      }
    }

    @Override
    public void onPageCommitVisible(android.webkit.WebView view, String url) {
      super.onPageCommitVisible(view, url);
      view.setVisibility(VISIBLE);
      if (view instanceof MaterialWebView) {
        ((MaterialWebView) view).mPendingUrl = null;
      }
      clearPendingHistory(view);
      if (mClient != null) {
        mClient.onPageCommitVisible(view, url);
      }
    }

    @Override
    public void onPageFinished(android.webkit.WebView view, String url) {
      super.onPageFinished(view, url);
      // Fallback for pages where onPageCommitVisible never fires (data: documents),
      // without revealing a page that a newer load has already superseded.
      if (view instanceof MaterialWebView) {
        MaterialWebView webView = (MaterialWebView) view;
        // Only local documents need this fallback; remote pages are revealed by
        // onPageCommitVisible, so a late finish for the same URL cannot flash.
        if (TextUtils.equals(webView.mPendingUrl, FILE)
            && (url == null
                || TextUtils.equals(url, FILE)
                || url.startsWith("data:"))) {
          view.setVisibility(VISIBLE);
          webView.mPendingUrl = null;
        }
      }
      clearPendingHistory(view);
      if (mClient != null) {
        mClient.onPageFinished(view, url);
      }
    }

    @Override
    public void doUpdateVisitedHistory(
        android.webkit.WebView view, String url, boolean isReload) {
      super.doUpdateVisitedHistory(view, url, isReload);
      if (mClient != null) {
        mClient.doUpdateVisitedHistory(view, url, isReload);
      }
    }

    @Override
    public void onReceivedError(
        android.webkit.WebView view,
        WebResourceRequest request,
        android.webkit.WebResourceError error) {
      if (request.isForMainFrame()
          && !in.rahulja.materialhn.AppUtils.isAbortedError(error)
          && view instanceof MaterialWebView) {
        // A load that never commits must not keep back navigation disabled, and
        // its late onPageFinished must not reveal the failed page.
        MaterialWebView webView = (MaterialWebView) view;
        webView.mClearHistoryOnCommit = false;
        webView.mPendingUrl = null;
      }
      if (mClient != null) {
        mClient.onReceivedError(view, request, error);
      }
    }

    @Override
    public void onReceivedHttpError(
        android.webkit.WebView view,
        WebResourceRequest request,
        WebResourceResponse errorResponse) {
      if (request.isForMainFrame()
          && errorResponse != null
          && errorResponse.getStatusCode() >= 400
          && view instanceof MaterialWebView) {
        // Mirror onReceivedError: a load that never commits must not keep back
        // navigation disabled, and its late finish must not reveal the page.
        MaterialWebView webView = (MaterialWebView) view;
        webView.mClearHistoryOnCommit = false;
        webView.mPendingUrl = null;
      }
      if (mClient != null) {
        mClient.onReceivedHttpError(view, request, errorResponse);
      } else {
        super.onReceivedHttpError(view, request, errorResponse);
      }
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onReceivedError(
        android.webkit.WebView view,
        int errorCode,
        String description,
        String failingUrl) {
      if (mClient != null) {
        mClient.onReceivedError(view, errorCode, description, failingUrl);
      } else {
        super.onReceivedError(view, errorCode, description, failingUrl);
      }
    }

    @Override
    public void onReceivedSslError(
        android.webkit.WebView view,
        android.webkit.SslErrorHandler handler,
        android.net.http.SslError error) {
      if (mClient != null) {
        mClient.onReceivedSslError(view, handler, error);
      } else {
        super.onReceivedSslError(view, handler, error);
      }
    }

    private static void clearPendingHistory(android.webkit.WebView view) {
      if (view instanceof MaterialWebView && ((MaterialWebView) view).mClearHistoryOnCommit) {
        ((MaterialWebView) view).mClearHistoryOnCommit = false;
        view.clearHistory();
      }
    }

    @Override
    public WebResourceResponse shouldInterceptRequest(
        android.webkit.WebView view, WebResourceRequest request) {
      if (view instanceof MaterialWebView) {
        WebResourceResponse response = ((MaterialWebView) view).interceptRequest(request);
        if (response != null) {
          return response;
        }
      }
      return mClient != null
          ? mClient.shouldInterceptRequest(view, request)
          : super.shouldInterceptRequest(view, request);
    }

    @Synthetic
    void wrap(WebViewClient client) {
      mClient = client;
    }
  }
}
