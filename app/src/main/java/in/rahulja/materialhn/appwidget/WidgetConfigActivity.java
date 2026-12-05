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

package in.rahulja.materialhn.appwidget;

import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import in.rahulja.materialhn.ThemedActivity;
import in.rahulja.materialhn.MaterialisticApplication;
import androidx.activity.OnBackPressedCallback;
import androidx.preference.PreferenceFragmentCompat;
import android.text.TextUtils;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.ProgressBar;

import in.rahulja.materialhn.R;

/**
 * An activity that allows the user to configure a new widget.
 */
public class WidgetConfigActivity extends ThemedActivity {
    private int mAppWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private Button mOkButton;
    private ProgressBar mProgressBar;
    private boolean mIsConfiguring = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ((MaterialisticApplication) getApplication()).applicationComponent.inject(this);
        setResult(RESULT_CANCELED);
        if (getIntent().getExtras() == null ||
                (mAppWidgetId = getIntent().getExtras().getInt(AppWidgetManager.EXTRA_APPWIDGET_ID,
                        AppWidgetManager.INVALID_APPWIDGET_ID)) == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish();
            return;
        }
        supportRequestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.activity_widget_config);
        mOkButton = findViewById(R.id.button_ok);
        mProgressBar = findViewById(R.id.progress_bar);
        if (savedInstanceState == null) {
            Bundle args = new Bundle();
            args.putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, mAppWidgetId);
            WidgetConfigurationFragment fragment = new WidgetConfigurationFragment();
            fragment.setArguments(args);
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.widget_preferences,
                            fragment,
                            WidgetConfigurationFragment.class.getName())
                    .commit();
        }
        mOkButton.setOnClickListener(v -> configure());

        // Use OnBackPressedCallback instead of deprecated onBackPressed()
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (mIsConfiguring) {
                    // Ignore back press while configuring to avoid RESULT_CANCELED
                    // which would cause the launcher to delete the widget.
                    return;
                }
                setEnabled(false);
                finish();
            }
        });
    }

    @Override
    protected boolean isDialogTheme() {
        return true;
    }

    /**
     * Finishes the widget configuration and returns the result.
     *
     * <p>The widget update performs blocking network calls, so it runs off the main thread.
     * The activity must still return {@link #RESULT_OK} when the update fails: a canceled
     * result makes the launcher delete the widget that was just placed.
     */
    private void configure() {
        mIsConfiguring = true;
        mOkButton.setEnabled(false);
        mProgressBar.setVisibility(View.VISIBLE);

        final int appWidgetId = mAppWidgetId;
        final android.content.Context appContext = getApplicationContext();
        new Thread(
                () -> {
                    try {
                        new WidgetHelper(appContext).configure(appWidgetId);
                    } catch (RuntimeException e) {
                        android.util.Log.w("WidgetConfigActivity", "Widget update failed", e);
                    }
                    runOnUiThread(
                            () -> {
                                mIsConfiguring = false;
                                mProgressBar.setVisibility(View.GONE);
                                mOkButton.setEnabled(true);
                                setResult(
                                        RESULT_OK,
                                        new Intent()
                                                .putExtra(
                                                        AppWidgetManager.EXTRA_APPWIDGET_ID,
                                                        appWidgetId));
                                finish();
                            });
                })
                .start();
    }

    /**
     * A fragment that hosts the widget configuration preferences.
     */
    public static class WidgetConfigurationFragment extends PreferenceFragmentCompat {

        private SharedPreferences.OnSharedPreferenceChangeListener mListener = (sharedPreferences, key) -> {
            if (TextUtils.equals(key, getString(R.string.pref_widget_query))) {
                setFilterQuery();
            }
        };

        @Override
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            getPreferenceManager().setSharedPreferencesName(WidgetHelper.getConfigName(
                    getArguments().getInt(AppWidgetManager.EXTRA_APPWIDGET_ID)));
            getPreferenceManager().getSharedPreferences()
                    .registerOnSharedPreferenceChangeListener(mListener);
            setFilterQuery();
        }

        @Override
        public void onCreatePreferences(Bundle bundle, String s) {
            addPreferencesFromResource(R.xml.preferences_widget);
        }

        @Override
        public void onDestroy() {
            super.onDestroy();
            getPreferenceManager().getSharedPreferences()
                    .unregisterOnSharedPreferenceChangeListener(mListener);
        }

        /**
         * Sets the summary for the filter query preference to its current value.
         */
        private void setFilterQuery() {
            String key = getString(R.string.pref_widget_query);
            getPreferenceManager().findPreference(key)
                    .setSummary(getPreferenceManager().getSharedPreferences()
                            .getString(key, null));
        }
    }
}
