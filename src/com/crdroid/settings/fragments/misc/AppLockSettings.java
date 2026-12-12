/*
 * Copyright (C) 2026 Xandroid Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.crdroid.settings.fragments.misc;

import android.os.Bundle;
import android.widget.Toast;

import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;

/**
 * Xandroid App Lock settings screen, opened from the gear icon on
 * the App Lock app list: fingerprint toggle, change PIN, relock timing.
 */
public class AppLockSettings extends SettingsPreferenceFragment implements
        Preference.OnPreferenceChangeListener {

    private static final String KEY_CHANGE_PIN = "app_lock_change_pin";
    private static final String KEY_RELOCK = "app_lock_relock";

    private ListPreference mRelock;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.app_lock_settings);

        Preference changePin = findPreference(KEY_CHANGE_PIN);
        changePin.setOnPreferenceClickListener(preference -> {
            startChangePinFlow();
            return true;
        });

        mRelock = findPreference(KEY_RELOCK);
        mRelock.setValue(String.valueOf(
                AppLockUtils.getRelockMode(getContext())));
        mRelock.setOnPreferenceChangeListener(this);
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (preference == mRelock) {
            AppLockUtils.setRelockMode(getContext(),
                    Integer.parseInt((String) newValue));
            return true;
        }
        return false;
    }

    private void startChangePinFlow() {
        AppLockPinDialog.show(getContext(), R.string.app_lock_change_pin_title,
                R.string.app_lock_enter_current_pin_message,
                new AppLockPinDialog.Callback() {
                    @Override
                    public void onPinEntered(String currentPin) {
                        if (!AppLockUtils.verifyPin(getContext(), currentPin)) {
                            Toast.makeText(getContext(),
                                    R.string.app_lock_pin_wrong,
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        AppLockPinDialog.showSetPin(getContext(),
                                new AppLockPinDialog.Callback() {
                                    @Override
                                    public void onPinEntered(String newPin) {
                                        if (AppLockUtils.setPin(getContext(),
                                                newPin)) {
                                            Toast.makeText(getContext(),
                                                    R.string.app_lock_pin_changed,
                                                    Toast.LENGTH_SHORT).show();
                                        }
                                    }

                                    @Override
                                    public void onCancelled() {
                                    }
                                });
                    }

                    @Override
                    public void onCancelled() {
                    }
                });
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }
}
