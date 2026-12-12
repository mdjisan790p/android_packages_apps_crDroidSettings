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
import android.content.Context;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.SystemProperties;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.SwitchPreference;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

/**
 * Advance user: power options writing real framework settings keys.
 *
 * Mode             -> Settings.Secure xandroid_power_mode (UI state) plus:
 *   Battery:     peak_refresh_rate=60, min_refresh_rate=0,  animation scales 1.0
 *   Balanced:    peak_refresh_rate=90, min_refresh_rate=0,  animation scales 1.0
 *   Performance: peak_refresh_rate=90, min_refresh_rate=90, animation scales 0.5
 *   Gaming:      same as Performance (core GPU push via init rc)
 * Mode also sets persist.sys.xandroid.mode; init rc writes cpufreq clock profile.
 * Performance/Gaming ask a heat warning dialog before applying.
 *
 * Force 90 Hz      -> Settings.System min_refresh_rate + peak_refresh_rate
 * Peak refresh     -> Settings.System peak_refresh_rate
 * Animation scale  -> Settings.Global window/transition/animator scales
 * USB debugging    -> Settings.Global adb_enabled
 * Stay awake       -> Settings.Global stay_on_while_plugged_in
 * Show touches     -> Settings.System show_touches
 * Screen timeout   -> Settings.System screen_off_timeout
 * Auto brightness  -> Settings.System screen_brightness_mode (1=auto)
 * Battery percent  -> Settings.System status_bar_show_battery_percent
 *                     (0=hide, 2=next to icon; SystemUI BatteryMeterViewController)
 * Always-on        -> Settings.Secure doze_always_on
 * Double tap wake  -> Settings.Secure double_tap_to_wake
 * Vibration        -> Settings.System haptic_feedback_enabled
 * RAM profile      -> Settings.Secure xandroid_ram_profile +
 *                     persist.sys.xandroid.ram (init rc vm tuning +
 *                     persist.sys.fw.bg_apps_limit). Mode also sets it:
 *                     Battery=keep, Balanced=balanced,
 *                     Performance/Gaming=game.
 */
@SearchIndexable
public class AdvanceUserSettings extends SettingsPreferenceFragment implements
        Preference.OnPreferenceChangeListener {

    public static final String TAG = "AdvanceUserSettings";

    private static final String KEY_MODE = "advance_mode";
    private static final String KEY_FORCE_90HZ = "advance_force_90hz";

    private static final String SECURE_POWER_MODE = "xandroid_power_mode";
    private static final String MODE_BATTERY = "battery";
    private static final String MODE_BALANCED = "balanced";
    private static final String MODE_PERFORMANCE = "performance";
    private static final String MODE_GAMING = "gaming";
    // Core clock control: init.xandroid-mode.rc triggers on this property
    // and writes cpufreq sysfs (see vendor_crdroid prebuilt init rc).
    private static final String PROP_MODE = "persist.sys.xandroid.mode";
    private static final String KEY_PEAK_REFRESH = "advance_peak_refresh";
    private static final String KEY_ANIMATION_SCALE = "advance_animation_scale";
    private static final String KEY_USB_DEBUG = "advance_usb_debug";
    private static final String KEY_STAY_AWAKE = "advance_stay_awake";
    private static final String KEY_SHOW_TOUCHES = "advance_show_touches";
    private static final String KEY_SCREEN_TIMEOUT = "advance_screen_timeout";
    private static final String KEY_AUTO_BRIGHTNESS = "advance_auto_brightness";
    private static final String KEY_BATTERY_PERCENT = "advance_battery_percent";
    private static final String KEY_AOD = "advance_aod";
    private static final String KEY_DT2W = "advance_dt2w";
    private static final String KEY_VIBRATION = "advance_vibration";
    private static final String KEY_RAM_PROFILE = "advance_ram_profile";
    private static final String SECURE_RAM_PROFILE = "xandroid_ram_profile";
    private static final String PROP_RAM = "persist.sys.xandroid.ram";
    private static final String RAM_KEEP = "keep";
    private static final String RAM_BALANCED = "balanced";
    private static final String RAM_GAME = "game";

    // BatteryManager.BATTERY_PLUGGED_AC | USB | WIRELESS
    private static final int STAY_AWAKE_ALL = 1 | 2 | 4;

    private ModeCardPreference mMode;
    private SwitchPreference mForce90Hz;
    private ListPreference mPeakRefresh;
    private ListPreference mAnimationScale;
    private SwitchPreference mUsbDebug;
    private SwitchPreference mStayAwake;
    private SwitchPreference mShowTouches;
    private ListPreference mScreenTimeout;
    private SwitchPreference mAutoBrightness;
    private SwitchPreference mBatteryPercent;
    private SwitchPreference mAod;
    private SwitchPreference mDt2w;
    private SwitchPreference mVibration;
    private ListPreference mRamProfile;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        addPreferencesFromResource(R.xml.advance_user_settings);

        final ContentResolver resolver = getContentResolver();

        mMode = findPreference(KEY_MODE);
        String mode = Settings.Secure.getString(resolver, SECURE_POWER_MODE);
        if (!MODE_BATTERY.equals(mode) && !MODE_PERFORMANCE.equals(mode)
                && !MODE_GAMING.equals(mode)) {
            mode = MODE_BALANCED;
        }
        mMode.setMode(mode);
        mMode.setOnModeSelectedListener(this::onModeSelected);

        mForce90Hz = findPreference(KEY_FORCE_90HZ);
        float minRate = Settings.System.getFloat(resolver,
                Settings.System.MIN_REFRESH_RATE, 0f);
        mForce90Hz.setChecked(minRate >= 90f);
        mForce90Hz.setOnPreferenceChangeListener(this);

        mPeakRefresh = findPreference(KEY_PEAK_REFRESH);
        float peakRate = Settings.System.getFloat(resolver,
                Settings.System.PEAK_REFRESH_RATE, 90f);
        mPeakRefresh.setValue(peakRate >= 90f ? "90" : "60");
        mPeakRefresh.setSummary(mPeakRefresh.getEntry());
        mPeakRefresh.setOnPreferenceChangeListener(this);

        mAnimationScale = findPreference(KEY_ANIMATION_SCALE);
        float scale = Settings.Global.getFloat(resolver,
                Settings.Global.WINDOW_ANIMATION_SCALE, 1f);
        mAnimationScale.setValue(String.valueOf(trimScale(scale)));
        mAnimationScale.setSummary(mAnimationScale.getEntry());
        mAnimationScale.setOnPreferenceChangeListener(this);

        mUsbDebug = findPreference(KEY_USB_DEBUG);
        mUsbDebug.setChecked(Settings.Global.getInt(resolver,
                Settings.Global.ADB_ENABLED, 0) != 0);
        mUsbDebug.setOnPreferenceChangeListener(this);

        mStayAwake = findPreference(KEY_STAY_AWAKE);
        mStayAwake.setChecked(Settings.Global.getInt(resolver,
                Settings.Global.STAY_ON_WHILE_PLUGGED_IN, 0) != 0);
        mStayAwake.setOnPreferenceChangeListener(this);

        mShowTouches = findPreference(KEY_SHOW_TOUCHES);
        mShowTouches.setChecked(Settings.System.getInt(resolver,
                Settings.System.SHOW_TOUCHES, 0) != 0);
        mShowTouches.setOnPreferenceChangeListener(this);

        mScreenTimeout = findPreference(KEY_SCREEN_TIMEOUT);
        int timeout = Settings.System.getInt(resolver,
                Settings.System.SCREEN_OFF_TIMEOUT, 30000);
        if (mScreenTimeout.findIndexOfValue(String.valueOf(timeout)) < 0) {
            timeout = 30000;
        }
        mScreenTimeout.setValue(String.valueOf(timeout));
        mScreenTimeout.setSummary(mScreenTimeout.getEntry());
        mScreenTimeout.setOnPreferenceChangeListener(this);

        mAutoBrightness = findPreference(KEY_AUTO_BRIGHTNESS);
        mAutoBrightness.setChecked(Settings.System.getInt(resolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC);
        mAutoBrightness.setOnPreferenceChangeListener(this);

        mBatteryPercent = findPreference(KEY_BATTERY_PERCENT);
        mBatteryPercent.setChecked(Settings.System.getInt(resolver,
                Settings.System.STATUS_BAR_SHOW_BATTERY_PERCENT, 0) != 0);
        mBatteryPercent.setOnPreferenceChangeListener(this);

        mAod = findPreference(KEY_AOD);
        mAod.setChecked(Settings.Secure.getInt(resolver,
                Settings.Secure.DOZE_ALWAYS_ON, 0) != 0);
        mAod.setOnPreferenceChangeListener(this);

        mDt2w = findPreference(KEY_DT2W);
        mDt2w.setChecked(Settings.Secure.getInt(resolver,
                Settings.Secure.DOUBLE_TAP_TO_WAKE, 0) != 0);
        mDt2w.setOnPreferenceChangeListener(this);

        mVibration = findPreference(KEY_VIBRATION);
        mVibration.setChecked(Settings.System.getInt(resolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0);
        mVibration.setOnPreferenceChangeListener(this);

        mRamProfile = findPreference(KEY_RAM_PROFILE);
        String ram = Settings.Secure.getString(resolver, SECURE_RAM_PROFILE);
        if (!RAM_KEEP.equals(ram) && !RAM_GAME.equals(ram)) {
            ram = RAM_BALANCED;
        }
        mRamProfile.setValue(ram);
        mRamProfile.setSummary(mRamProfile.getEntry());
        mRamProfile.setOnPreferenceChangeListener(this);
    }

    private void applyRamProfile(String profile) {
        if (!RAM_KEEP.equals(profile) && !RAM_GAME.equals(profile)) {
            profile = RAM_BALANCED;
        }
        Settings.Secure.putString(getContentResolver(),
                SECURE_RAM_PROFILE, profile);
        // init rc applies vm tuning + bg apps limit for this profile.
        SystemProperties.set(PROP_RAM, profile);
        if (mRamProfile != null) {
            mRamProfile.setValue(profile);
            mRamProfile.setSummary(mRamProfile.getEntry());
        }
    }

    private void applyMode(String mode) {
        final ContentResolver resolver = getContentResolver();
        float peak;
        float min;
        float scale;
        if (MODE_BATTERY.equals(mode)) {
            peak = 60f;
            min = 0f;
            scale = 1f;
        } else if (MODE_PERFORMANCE.equals(mode) || MODE_GAMING.equals(mode)) {
            peak = 90f;
            min = 90f;
            scale = 0.5f;
        } else {
            mode = MODE_BALANCED;
            peak = 90f;
            min = 0f;
            scale = 1f;
        }
        Settings.Secure.putString(resolver, SECURE_POWER_MODE, mode);
        // Core level: init rc applies CPU/GPU clock profile for this mode.
        SystemProperties.set(PROP_MODE, mode);
        // RAM follows mode: game priority for Performance/Gaming.
        applyRamProfile(MODE_BATTERY.equals(mode) ? RAM_KEEP
                : (MODE_PERFORMANCE.equals(mode) || MODE_GAMING.equals(mode))
                        ? RAM_GAME : RAM_BALANCED);
        Settings.System.putFloat(resolver, Settings.System.PEAK_REFRESH_RATE, peak);
        Settings.System.putFloat(resolver, Settings.System.MIN_REFRESH_RATE, min);
        Settings.Global.putFloat(resolver,
                Settings.Global.WINDOW_ANIMATION_SCALE, scale);
        Settings.Global.putFloat(resolver,
                Settings.Global.TRANSITION_ANIMATION_SCALE, scale);
        Settings.Global.putFloat(resolver,
                Settings.Global.ANIMATOR_DURATION_SCALE, scale);
        // Reflect the new key values in the other preferences immediately.
        mForce90Hz.setChecked(min >= 90f);
        mPeakRefresh.setValue(peak >= 90f ? "90" : "60");
        mPeakRefresh.setSummary(mPeakRefresh.getEntry());
        mAnimationScale.setValue(trimScale(scale));
        mAnimationScale.setSummary(mAnimationScale.getEntry());
        mMode.setMode(mode);
    }

    private static String trimScale(float scale) {
        if (scale == 0f) return "0";
        if (scale <= 0.5f) return "0.5";
        if (scale <= 1f) return "1";
        return "1.5";
    }

    private void onModeSelected(final String mode) {
        if (MODE_PERFORMANCE.equals(mode) || MODE_GAMING.equals(mode)) {
            // Heat warning first; apply only on confirm, card highlight
            // moves only after applyMode.
            new AlertDialog.Builder(getContext())
                    .setTitle(R.string.advance_mode_warning_title)
                    .setMessage(R.string.advance_mode_warning_message)
                    .setPositiveButton(android.R.string.ok, (d, w) -> applyMode(mode))
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
            return;
        }
        applyMode(mode);
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final ContentResolver resolver = getContentResolver();

        if (preference == mForce90Hz) {
            boolean on = (Boolean) newValue;
            Settings.System.putFloat(resolver,
                    Settings.System.MIN_REFRESH_RATE, on ? 90f : 0f);
            if (on) {
                Settings.System.putFloat(resolver,
                        Settings.System.PEAK_REFRESH_RATE, 90f);
                mPeakRefresh.setValue("90");
                mPeakRefresh.setSummary(mPeakRefresh.getEntry());
            }
            return true;
        } else if (preference == mPeakRefresh) {
            float rate = Float.parseFloat((String) newValue);
            Settings.System.putFloat(resolver,
                    Settings.System.PEAK_REFRESH_RATE, rate);
            mPeakRefresh.setSummary(
                    mPeakRefresh.getEntries()[mPeakRefresh.findIndexOfValue((String) newValue)]);
            return true;
        } else if (preference == mAnimationScale) {
            float scale = Float.parseFloat((String) newValue);
            Settings.Global.putFloat(resolver,
                    Settings.Global.WINDOW_ANIMATION_SCALE, scale);
            Settings.Global.putFloat(resolver,
                    Settings.Global.TRANSITION_ANIMATION_SCALE, scale);
            Settings.Global.putFloat(resolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE, scale);
            mAnimationScale.setSummary(
                    mAnimationScale.getEntries()[mAnimationScale.findIndexOfValue((String) newValue)]);
            return true;
        } else if (preference == mUsbDebug) {
            Settings.Global.putInt(resolver, Settings.Global.ADB_ENABLED,
                    (Boolean) newValue ? 1 : 0);
            return true;
        } else if (preference == mStayAwake) {
            Settings.Global.putInt(resolver,
                    Settings.Global.STAY_ON_WHILE_PLUGGED_IN,
                    (Boolean) newValue ? STAY_AWAKE_ALL : 0);
            return true;
        } else if (preference == mShowTouches) {
            Settings.System.putInt(resolver, Settings.System.SHOW_TOUCHES,
                    (Boolean) newValue ? 1 : 0);
            return true;
        } else if (preference == mScreenTimeout) {
            Settings.System.putInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT,
                    Integer.parseInt((String) newValue));
            mScreenTimeout.setSummary(mScreenTimeout.getEntries()[
                    mScreenTimeout.findIndexOfValue((String) newValue)]);
            return true;
        } else if (preference == mAutoBrightness) {
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                    (Boolean) newValue
                            ? Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                            : Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            return true;
        } else if (preference == mBatteryPercent) {
            // 0 = hide, 2 = percent next to battery icon.
            Settings.System.putInt(resolver,
                    Settings.System.STATUS_BAR_SHOW_BATTERY_PERCENT,
                    (Boolean) newValue ? 2 : 0);
            return true;
        } else if (preference == mAod) {
            Settings.Secure.putInt(resolver, Settings.Secure.DOZE_ALWAYS_ON,
                    (Boolean) newValue ? 1 : 0);
            return true;
        } else if (preference == mDt2w) {
            Settings.Secure.putInt(resolver, Settings.Secure.DOUBLE_TAP_TO_WAKE,
                    (Boolean) newValue ? 1 : 0);
            return true;
        } else if (preference == mRamProfile) {
            applyRamProfile((String) newValue);
            return true;
        } else if (preference == mVibration) {
            Settings.System.putInt(resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED,
                    (Boolean) newValue ? 1 : 0);
            return true;
        }
        return false;
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.advance_user_settings);
}
