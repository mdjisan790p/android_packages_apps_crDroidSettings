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
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.android.settings.R;

/**
 * Master password text-entry dialog in Settings style.
 *
 * The master password (10-16 characters) also works instead of the PIN
 * for sensitive actions, so this dialog has two modes:
 *   showSetMaster - two-step set + confirm for a new master password
 *   showVerify    - single entry verified as PIN or master password
 *                   by the caller (AppLockUtils.verifyPinOrMaster)
 *
 * The caller sequences the steps and does the verification; this class
 * only collects the entry and reports it through the callback.
 */
public final class AppLockMasterDialog {

    public interface Callback {
        void onPasswordEntered(String password);
        void onCancelled();
    }

    private AppLockMasterDialog() {
    }

    /**
     * Shows the text entry.
     *
     * @param titleRes dialog title string resource
     * @param messageRes instruction line under the title
     * @param minLength minimum accepted length, 0 for no minimum
     * @param tooShortRes toast shown when shorter than minLength
     */
    private static void show(Context context, int titleRes, int messageRes,
            int minLength, int tooShortRes, Callback callback) {
        View view = LayoutInflater.from(context)
                .inflate(R.layout.app_lock_master_dialog, null);
        TextView message = view.findViewById(R.id.app_lock_master_message);
        EditText input = view.findViewById(R.id.app_lock_master_input);
        CheckBox showPassword = view.findViewById(R.id.app_lock_master_show);
        message.setText(messageRes);

        showPassword.setOnCheckedChangeListener((button, checked) -> {
            int selection = input.getSelectionStart();
            input.setInputType(checked
                    ? InputType.TYPE_CLASS_TEXT
                            | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    : InputType.TYPE_CLASS_TEXT
                            | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            input.setSelection(Math.max(selection, 0));
        });

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(titleRes)
                .setView(view)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(android.R.string.cancel,
                        (d, which) -> callback.onCancelled())
                .setOnCancelListener(d -> callback.onCancelled())
                .create();

        dialog.show();
        // Keep the dialog open until the entry length is valid.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String entry = input.getText().toString();
            if (entry.length() < minLength) {
                Toast.makeText(context, tooShortRes,
                        Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            callback.onPasswordEntered(entry);
        });
    }

    /** Two-step flow: enter new master password, then confirm it. */
    public static void showSetMaster(Context context, int titleRes,
            Callback callback) {
        show(context, titleRes, R.string.app_lock_set_master_message,
                AppLockUtils.MASTER_MIN_LENGTH,
                R.string.app_lock_master_too_short, new Callback() {
                    @Override
                    public void onPasswordEntered(String first) {
                        show(context, titleRes,
                                R.string.app_lock_confirm_master_message,
                                AppLockUtils.MASTER_MIN_LENGTH,
                                R.string.app_lock_master_too_short,
                                new Callback() {
                                    @Override
                                    public void onPasswordEntered(
                                            String second) {
                                        if (first.equals(second)) {
                                            callback.onPasswordEntered(first);
                                        } else {
                                            Toast.makeText(context,
                                                    R.string.app_lock_master_mismatch,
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

    /**
     * Single entry for PIN-or-master verification. No length minimum
     * here: a short entry simply fails verification in the caller.
     */
    public static void showVerify(Context context, int titleRes,
            Callback callback) {
        show(context, titleRes, R.string.app_lock_verify_message,
                0, 0, callback);
    }
}
