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

import android.app.AlertDialog;
import android.os.Bundle;
import android.widget.Toast;

import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;

/**
 * Xandroid App Lock settings screen, opened from the gear icon on
 * the App Lock app list: fingerprint toggle, change PIN, change
 * master password, relock timing, disable App Lock.
 *
 * Change PIN, change master and disable all verify first, and the
 * master password is accepted instead of the PIN for each of them.
 */
public class AppLockSettings extends SettingsPreferenceFragment implements
        Preference.OnPreferenceChangeListener {

    private static final String KEY_CHANGE_PIN = "app_lock_change_pin";
    private static final String KEY_CHANGE_MASTER = "app_lock_change_master";
    private static final String KEY_RELOCK = "app_lock_relock";
    private static final String KEY_DISABLE = "app_lock_disable";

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

        Preference changeMaster = findPreference(KEY_CHANGE_MASTER);
        changeMaster.setOnPreferenceClickListener(preference -> {
            startChangeMasterFlow();
            return true;
        });

        mRelock = findPreference(KEY_RELOCK);
        mRelock.setValue(String.valueOf(
                AppLockUtils.getRelockMode(getContext())));
        mRelock.setOnPreferenceChangeListener(this);

        Preference disable = findPreference(KEY_DISABLE);
        disable.setOnPreferenceClickListener(preference -> {
            startDisableFlow();
            return true;
        });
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

    /**
     * Verifies the current PIN or master password, then runs the
     * action. Wrong entry shows a toast and stops the flow.
     */
    private void verifyPinOrMaster(int titleRes, Runnable onVerified) {
        AppLockMasterDialog.showVerify(getContext(), titleRes,
                new AppLockMasterDialog.Callback() {
                    @Override
                    public void onPasswordEntered(String entry) {
                        if (!AppLockUtils.verifyPinOrMaster(getContext(),
                                entry)) {
                            Toast.makeText(getContext(),
                                    R.string.app_lock_verify_wrong,
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        onVerified.run();
                    }

                    @Override
                    public void onCancelled() {
                    }
                });
    }

    private void startChangePinFlow() {
        verifyPinOrMaster(R.string.app_lock_change_pin_title, () ->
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
                        }));
    }

    private void startChangeMasterFlow() {
        verifyPinOrMaster(R.string.app_lock_change_master_title, () ->
                AppLockMasterDialog.showSetMaster(getContext(),
                        R.string.app_lock_change_master_title,
                        new AppLockMasterDialog.Callback() {
                            @Override
                            public void onPasswordEntered(String newMaster) {
                                if (AppLockUtils.setMaster(getContext(),
                                        newMaster)) {
                                    Toast.makeText(getContext(),
                                            R.string.app_lock_master_changed,
                                            Toast.LENGTH_SHORT).show();
                                }
                            }

                            @Override
                            public void onCancelled() {
                            }
                        }));
    }

    private void startDisableFlow() {
        verifyPinOrMaster(R.string.app_lock_disable_title, () ->
                new AlertDialog.Builder(getContext())
                        .setTitle(R.string.app_lock_disable_title)
                        .setMessage(R.string.app_lock_disable_confirm_message)
                        .setPositiveButton(R.string.app_lock_disable_button,
                                (dialog, which) -> {
                                    AppLockUtils.clearAll(getContext());
                                    Toast.makeText(getContext(),
                                            R.string.app_lock_disabled,
                                            Toast.LENGTH_SHORT).show();
                                    finishFragment();
                                })
                        .setNegativeButton(android.R.string.cancel, null)
                        .show());
    }

    private void finishFragment() {
        if (getActivity() != null) {
            getActivity().getSupportFragmentManager().popBackStack();
        }
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }
}
