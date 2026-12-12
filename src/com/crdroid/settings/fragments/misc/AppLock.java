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

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreference;

import com.android.internal.logging.nano.MetricsProto;
import com.android.settings.R;
import com.android.settings.SettingsActivity;
import com.android.settings.SettingsPreferenceFragment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Xandroid App Lock main screen.
 *
 * First visit: forces PIN setup (4-16 digits, with confirmation),
 * then master password setup (10-16 characters, with confirmation).
 * Both are required before the app list is shown. If a PIN exists but
 * no master password (e.g. setup was interrupted), visiting prompts
 * for the master password first.
 * After that: list of launchable apps, one toggle per app.
 * The gear in the toolbar opens AppLockSettings.
 */
public class AppLock extends SettingsPreferenceFragment implements
        Preference.OnPreferenceChangeListener {

    private static final String TAG = "AppLock";
    private static final int MENU_SETTINGS = Menu.FIRST;

    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());

    // True once PIN + master setup finished and the app list is shown.
    // Lets onResume re-run setup if App Lock was disabled from the
    // settings screen while this fragment stayed on the back stack.
    private boolean mSetupComplete;

    private static class AppEntry implements Comparable<AppEntry> {
        final String packageName;
        final String label;
        final Drawable icon;

        AppEntry(String packageName, String label, Drawable icon) {
            this.packageName = packageName;
            this.label = label;
            this.icon = icon;
        }

        @Override
        public int compareTo(AppEntry other) {
            return label.compareToIgnoreCase(other.label);
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
        startSetupFlow();
    }

    @Override
    public void onResume() {
        super.onResume();
        // Returning from AppLockSettings after disabling App Lock:
        // PIN/master are gone, so setup must run again instead of
        // showing the stale app list.
        if (mSetupComplete && getContext() != null
                && (!AppLockUtils.isPinSet(getContext())
                        || !AppLockUtils.hasMaster(getContext()))) {
            mSetupComplete = false;
            startSetupFlow();
        }
    }

    /**
     * PIN first (if missing), then master password (if missing).
     * The app list only loads once both exist; cancelling either
     * step leaves the screen. A PIN stored without a master is kept,
     * so the next visit resumes at the master step.
     */
    private void startSetupFlow() {
        if (!AppLockUtils.isPinSet(getContext())) {
            AppLockPinDialog.showSetPin(getContext(),
                    new AppLockPinDialog.Callback() {
                        @Override
                        public void onPinEntered(String pin) {
                            if (AppLockUtils.setPin(getContext(), pin)) {
                                Toast.makeText(getContext(),
                                        R.string.app_lock_pin_set,
                                        Toast.LENGTH_SHORT).show();
                                startMasterSetup();
                            } else {
                                finishFragment();
                            }
                        }

                        @Override
                        public void onCancelled() {
                            finishFragment();
                        }
                    });
        } else if (!AppLockUtils.hasMaster(getContext())) {
            startMasterSetup();
        } else {
            loadAppList();
        }
    }

    private void startMasterSetup() {
        AppLockMasterDialog.showSetMaster(getContext(),
                R.string.app_lock_title,
                new AppLockMasterDialog.Callback() {
                    @Override
                    public void onPasswordEntered(String master) {
                        if (AppLockUtils.setMaster(getContext(), master)) {
                            Toast.makeText(getContext(),
                                    R.string.app_lock_master_set,
                                    Toast.LENGTH_SHORT).show();
                            loadAppList();
                        } else {
                            finishFragment();
                        }
                    }

                    @Override
                    public void onCancelled() {
                        finishFragment();
                    }
                });
    }

    @Override
    public void onDestroy() {
        mExecutor.shutdownNow();
        super.onDestroy();
    }

    private void finishFragment() {
        if (getActivity() != null) {
            getActivity().getSupportFragmentManager().popBackStack();
        }
    }

    private void loadAppList() {
        final Context context = getContext();
        if (context == null) {
            return;
        }
        mSetupComplete = true;
        mExecutor.execute(() -> {
            List<AppEntry> apps = queryLaunchableApps(context);
            mMainHandler.post(() -> {
                if (isAdded()) {
                    showAppList(apps);
                }
            });
        });
    }

    private List<AppEntry> queryLaunchableApps(Context context) {
        PackageManager pm = context.getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(intent, 0);

        Map<String, AppEntry> byPackage = new HashMap<>();
        for (ResolveInfo info : resolved) {
            String packageName = info.activityInfo.packageName;
            // Never lock Settings itself or SystemUI: the user must
            // always be able to get back in to change the PIN.
            if ("com.android.settings".equals(packageName)
                    || "com.android.systemui".equals(packageName)
                    || "android".equals(packageName)) {
                continue;
            }
            if (!byPackage.containsKey(packageName)) {
                CharSequence label = info.loadLabel(pm);
                byPackage.put(packageName, new AppEntry(packageName,
                        label != null ? label.toString() : packageName,
                        info.loadIcon(pm)));
            }
        }
        List<AppEntry> apps = new ArrayList<>(byPackage.values());
        Collections.sort(apps);
        return apps;
    }

    private void showAppList(List<AppEntry> apps) {
        Context context = getContext();
        if (context == null) {
            return;
        }
        PreferenceScreen screen = getPreferenceManager()
                .createPreferenceScreen(context);
        Set<String> locked = AppLockUtils.getLockedPackages(context);

        for (AppEntry app : apps) {
            SwitchPreference pref = new SwitchPreference(context);
            pref.setKey(app.packageName);
            pref.setTitle(app.label);
            pref.setIcon(app.icon);
            pref.setPersistent(false);
            pref.setChecked(locked.contains(app.packageName));
            pref.setOnPreferenceChangeListener(this);
            screen.addPreference(pref);
        }
        setPreferenceScreen(screen);
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (getContext() == null) {
            return false;
        }
        AppLockUtils.setPackageLocked(getContext(), preference.getKey(),
                (Boolean) newValue);
        return true;
    }

    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        MenuItem item = menu.add(Menu.NONE, MENU_SETTINGS, 0,
                R.string.app_lock_settings_title);
        item.setIcon(R.drawable.ic_settings_cogs);
        item.setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        super.onCreateOptionsMenu(menu, inflater);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == MENU_SETTINGS) {
            if (getActivity() instanceof SettingsActivity) {
                ((SettingsActivity) getActivity()).startPreferencePanel(
                        AppLockSettings.class.getName(), null,
                        R.string.app_lock_settings_title, null, this, 0);
            }
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public int getMetricsCategory() {
        return MetricsProto.MetricsEvent.CRDROID_SETTINGS;
    }
}
