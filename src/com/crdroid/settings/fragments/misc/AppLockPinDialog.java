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
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import com.android.settings.R;

/**
 * PIN pad dialog in Settings style, used for first-time PIN setup,
 * PIN confirmation and current-PIN verification (change PIN flow).
 *
 * The caller sequences the steps; this class only collects one PIN
 * entry of 4-16 digits and reports it through the callback.
 */
public final class AppLockPinDialog {

    public interface Callback {
        void onPinEntered(String pin);
        void onCancelled();
    }

    private AppLockPinDialog() {
    }

    /**
     * Shows the PIN pad.
     *
     * @param titleRes dialog title string resource
     * @param messageRes instruction line under the title
     */
    public static void show(Context context, int titleRes, int messageRes,
            Callback callback) {
        View view = LayoutInflater.from(context)
                .inflate(R.layout.app_lock_pin_dialog, null);
        TextView message = view.findViewById(R.id.app_lock_pin_message);
        TextView dots = view.findViewById(R.id.app_lock_pin_dots);
        message.setText(messageRes);

        StringBuilder pin = new StringBuilder();
        Runnable updateDots = () -> {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < pin.length(); i++) {
                sb.append('●');
            }
            dots.setText(sb.toString());
        };
        updateDots.run();

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(titleRes)
                .setView(view)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(android.R.string.cancel,
                        (d, which) -> callback.onCancelled())
                .setOnCancelListener(d -> callback.onCancelled())
                .create();

        int[] digitIds = {
                R.id.app_lock_key_0, R.id.app_lock_key_1, R.id.app_lock_key_2,
                R.id.app_lock_key_3, R.id.app_lock_key_4, R.id.app_lock_key_5,
                R.id.app_lock_key_6, R.id.app_lock_key_7, R.id.app_lock_key_8,
                R.id.app_lock_key_9,
        };
        for (int i = 0; i < digitIds.length; i++) {
            final int digit = i;
            Button key = view.findViewById(digitIds[i]);
            key.setOnClickListener(v -> {
                if (pin.length() < AppLockUtils.PIN_MAX_LENGTH) {
                    pin.append(digit);
                    updateDots.run();
                }
            });
        }
        Button delete = view.findViewById(R.id.app_lock_key_delete);
        delete.setOnClickListener(v -> {
            if (pin.length() > 0) {
                pin.deleteCharAt(pin.length() - 1);
                updateDots.run();
            }
        });

        dialog.show();
        // Keep the dialog open until the PIN length is valid.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (pin.length() < AppLockUtils.PIN_MIN_LENGTH) {
                Toast.makeText(context, R.string.app_lock_pin_too_short,
                        Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            callback.onPinEntered(pin.toString());
        });
    }

    /** Two-step flow: enter new PIN, then confirm it. */
    public static void showSetPin(Context context, Callback callback) {
        show(context, R.string.app_lock_title,
                R.string.app_lock_set_pin_message, new Callback() {
                    @Override
                    public void onPinEntered(String firstPin) {
                        show(context, R.string.app_lock_title,
                                R.string.app_lock_confirm_pin_message,
                                new Callback() {
                                    @Override
                                    public void onPinEntered(String secondPin) {
                                        if (firstPin.equals(secondPin)) {
                                            callback.onPinEntered(firstPin);
                                        } else {
                                            Toast.makeText(context,
                                                    R.string.app_lock_pin_mismatch,
                                                    Toast.LENGTH_SHORT).show();
                                            callback.onCancelled();
                                        }
                                    }

                                    @Override
                                    public void onCancelled() {
                                        callback.onCancelled();
                                    }
                                });
                    }

                    @Override
                    public void onCancelled() {
                        callback.onCancelled();
                    }
                });
    }
}
