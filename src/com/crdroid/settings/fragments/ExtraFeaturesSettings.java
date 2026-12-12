/*
 * Copyright (C) 2026 Xandroid Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.crdroid.settings.fragments;

import android.content.ContentResolver;
import android.os.Bundle;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.SeekBarPreference;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

/**
 * Extra features: torch and gesture shortcuts. Every gesture is an
 * action selector with None (do nothing) as an option and the default,
 * so one gesture can never be bound to two actions at once: picking
 * Torch for shake/fingerprint double-tap replaces Screenshot and the
 * other way round (mutual exclusion is inherent in the selector).
 *
 * Settings.Secure keys written here (read by framework/SystemUI):
 *   xandroid_torch_power_longpress  int 0=None, 1=Torch (default 0)
 *   xandroid_torch_power_seconds    int 1-5, hold time (default 2)
 *   xandroid_shake_action           String none|torch|screenshot
 *   xandroid_fingerprint_dt_action  String none|torch|screenshot
 *
 * Torch already has a quick settings tile; three-finger swipe and
 * Power + Volume down screenshots already exist. Those are notes on
 * this page, not toggles.
 */
@SearchIndexable
public class ExtraFeaturesSettings extends SettingsPreferenceFragment implements
        Preference.OnPreferenceChangeListener {

    public static final String TAG = "ExtraFeaturesSettings";

    private static final String KEY_POWER_ACTION = "extra_torch_power_action";
    private static final String KEY_POWER_SECONDS = "extra_torch_power_seconds";
    private static final String KEY_SHAKE_ACTION = "extra_shake_action";
    private static final String KEY_FINGERPRINT_DT_ACTION = "extra_fingerprint_dt_action";

    private static final String SECURE_TORCH_POWER_LONGPRESS =
            "xandroid_torch_power_longpress";
    private static final String SECURE_TORCH_POWER_SECONDS =
            "xandroid_torch_power_seconds";
    private static final String SECURE_SHAKE_ACTION = "xandroid_shake_action";
    private static final String SECURE_FINGERPRINT_DT_ACTION =
            "xandroid_fingerprint_dt_action";

    private static final String ACTION_NONE = "none";
    private static final String ACTION_TORCH = "torch";
    private static final String ACTION_SCREENSHOT = "screenshot";

    private static final int SECONDS_MIN = 1;
    private static final int SECONDS_MAX = 5;
    private static final int SECONDS_DEFAULT = 2;

    private ListPreference mPowerAction;
    private SeekBarPreference mPowerSeconds;
    private ListPreference mShakeAction;
    private ListPreference mFingerprintDtAction;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.extra_features_settings);

        final ContentResolver resolver = getContentResolver();

        mPowerAction = findPreference(KEY_POWER_ACTION);
        boolean powerTorch = Settings.Secure.getInt(resolver,
                SECURE_TORCH_POWER_LONGPRESS, 0) != 0;
        mPowerAction.setValue(powerTorch ? ACTION_TORCH : ACTION_NONE);
        mPowerAction.setSummary(mPowerAction.getEntry());
        mPowerAction.setOnPreferenceChangeListener(this);

        mPowerSeconds = findPreference(KEY_POWER_SECONDS);
        int seconds = Settings.Secure.getInt(resolver,
                SECURE_TORCH_POWER_SECONDS, SECONDS_DEFAULT);
        seconds = Math.max(SECONDS_MIN, Math.min(SECONDS_MAX, seconds));
        mPowerSeconds.setMin(SECONDS_MIN);
        mPowerSeconds.setMax(SECONDS_MAX);
        mPowerSeconds.setSeekBarIncrement(1);
        mPowerSeconds.setShowSeekBarValue(true);
        mPowerSeconds.setValue(seconds);
        updateSecondsSummary(seconds);
        // Hold time only matters when the power action is Torch.
        mPowerSeconds.setEnabled(powerTorch);
        mPowerSeconds.setOnPreferenceChangeListener(this);

        mShakeAction = findPreference(KEY_SHAKE_ACTION);
        mShakeAction.setValue(validGestureAction(Settings.Secure.getString(
                resolver, SECURE_SHAKE_ACTION)));
        mShakeAction.setSummary(mShakeAction.getEntry());
        mShakeAction.setOnPreferenceChangeListener(this);

        mFingerprintDtAction = findPreference(KEY_FINGERPRINT_DT_ACTION);
        mFingerprintDtAction.setValue(validGestureAction(Settings.Secure.getString(
                resolver, SECURE_FINGERPRINT_DT_ACTION)));
        mFingerprintDtAction.setSummary(mFingerprintDtAction.getEntry());
        mFingerprintDtAction.setOnPreferenceChangeListener(this);
    }

    private static String validGestureAction(String action) {
        if (ACTION_TORCH.equals(action) || ACTION_SCREENSHOT.equals(action)) {
            return action;
        }
        return ACTION_NONE;
    }

    private void updateSecondsSummary(int seconds) {
        mPowerSeconds.setSummary(getString(
                R.string.extra_torch_seconds_summary, seconds));
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final ContentResolver resolver = getContentResolver();

        if (preference == mPowerAction) {
            boolean torch = ACTION_TORCH.equals(newValue);
            Settings.Secure.putInt(resolver,
                    SECURE_TORCH_POWER_LONGPRESS, torch ? 1 : 0);
            mPowerAction.setSummary(mPowerAction.getEntries()[
                    mPowerAction.findIndexOfValue((String) newValue)]);
            mPowerSeconds.setEnabled(torch);
            return true;
        } else if (preference == mPowerSeconds) {
            int seconds = Math.max(SECONDS_MIN,
                    Math.min(SECONDS_MAX, (Integer) newValue));
            Settings.Secure.putInt(resolver,
                    SECURE_TORCH_POWER_SECONDS, seconds);
            updateSecondsSummary(seconds);
            return true;
        } else if (preference == mShakeAction) {
            String action = validGestureAction((String) newValue);
            Settings.Secure.putString(resolver, SECURE_SHAKE_ACTION, action);
            mShakeAction.setSummary(mShakeAction.getEntries()[
                    mShakeAction.findIndexOfValue(action)]);
            return true;
        } else if (preference == mFingerprintDtAction) {
            String action = validGestureAction((String) newValue);
            Settings.Secure.putString(resolver,
                    SECURE_FINGERPRINT_DT_ACTION, action);
            mFingerprintDtAction.setSummary(mFingerprintDtAction.getEntries()[
                    mFingerprintDtAction.findIndexOfValue(action)]);
            return true;
        }
        return false;
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.extra_features_settings);
}
