package in.rahulja.materialhn.widget;

import android.app.Activity;
import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import in.rahulja.materialhn.R;

/** In-page find controls (query, match counter, soft keyboard). */
public final class WebFindInPage {

    private final EditText mEditText;
    private final View mButtonNext;

    public WebFindInPage(EditText editText, View buttonNext) {
        mEditText = editText;
        mButtonNext = buttonNext;
        if (mButtonNext != null) {
            mButtonNext.setEnabled(false);
        }
    }

    public void requestFocus() {
        if (mEditText != null) {
            mEditText.requestFocus();
        }
    }

    public void setNextClickListener(View.OnClickListener listener) {
        if (mButtonNext != null) {
            mButtonNext.setOnClickListener(listener);
        }
    }

    public void setEditorActionListener(TextView.OnEditorActionListener listener) {
        if (mEditText != null) {
            mEditText.setOnEditorActionListener(listener);
        }
    }

    public void find(MaterialWebView webView, Activity activity) {
        if (mEditText == null || webView == null) {
            return;
        }
        String query = mEditText.getText().toString().trim();
        if (TextUtils.isEmpty(query)) {
            return;
        }
        webView.setFindListener(
                (activeMatchOrdinal, numberOfMatches, isDoneCounting) -> {
                    if (isDoneCounting) {
                        handleResults(numberOfMatches, activity);
                    }
                });
        webView.findAllAsync(query);
    }

    private void handleResults(int numberOfMatches, Activity activity) {
        if (mButtonNext != null) {
            mButtonNext.setEnabled(numberOfMatches > 0);
        }
        if (numberOfMatches == 0) {
            if (activity != null) {
                Toast.makeText(activity, R.string.no_matches, Toast.LENGTH_SHORT).show();
            }
        } else {
            toggleSoftKeyboard(activity, false);
        }
    }

    public void toggleSoftKeyboard(Activity activity, boolean visible) {
        if (activity == null || mEditText == null) {
            return;
        }
        InputMethodManager imm =
                (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm == null) {
            return;
        }
        if (visible) {
            imm.showSoftInput(mEditText, InputMethodManager.SHOW_IMPLICIT);
        } else {
            imm.hideSoftInputFromWindow(mEditText.getWindowToken(), 0);
        }
    }

    public void reset(Activity activity, MaterialWebView webView) {
        if (mEditText != null) {
            mEditText.setText(null);
        }
        if (mButtonNext != null) {
            mButtonNext.setEnabled(false);
        }
        toggleSoftKeyboard(activity, false);
        if (webView != null) {
            webView.clearMatches();
        }
    }
}
