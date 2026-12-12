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

import android.content.ContentResolver;
import android.content.Context;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.TextUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Shared storage helpers for Xandroid App Lock.
 *
 * All state lives in Settings.Secure so that system_server can read it
 * directly when enforcement lands (Part 3), without any IPC to Settings.
 *
 * Keys:
 *   app_lock_pin_hash    String  "saltHex:sha256Hex" of the PIN
 *   app_lock_master_hash String  "saltHex:sha256Hex" of the master
 *                                password (10-16 chars, also accepted
 *                                instead of the PIN for sensitive actions)
 *   app_lock_packages    String  comma-separated locked package names
 *   app_lock_fingerprint int     1 = fingerprint unlock allowed, 0 = PIN only
 *   app_lock_relock      int     0 = every time, 1 = after 2 minutes,
 *                                2 = after phone lock
 */
public final class AppLockUtils {

    public static final String KEY_PIN_HASH = "app_lock_pin_hash";
    public static final String KEY_MASTER_HASH = "app_lock_master_hash";
    public static final String KEY_PACKAGES = "app_lock_packages";
    public static final String KEY_FINGERPRINT = "app_lock_fingerprint";
    public static final String KEY_RELOCK = "app_lock_relock";

    public static final int RELOCK_EVERY_TIME = 0;
    public static final int RELOCK_AFTER_2_MINUTES = 1;
    public static final int RELOCK_AFTER_PHONE_LOCK = 2;

    public static final int PIN_MIN_LENGTH = 4;
    public static final int PIN_MAX_LENGTH = 16;

    public static final int MASTER_MIN_LENGTH = 10;
    public static final int MASTER_MAX_LENGTH = 16;

    private AppLockUtils() {
    }

    public static boolean isPinSet(Context context) {
        return !TextUtils.isEmpty(getPinHash(context));
    }

    public static String getPinHash(Context context) {
        return Settings.Secure.getStringForUser(context.getContentResolver(),
                KEY_PIN_HASH, UserHandle.USER_CURRENT);
    }

    /** Stores a new PIN as salted SHA-256. Returns false on failure. */
    public static boolean setPin(Context context, String pin) {
        if (pin == null || pin.length() < PIN_MIN_LENGTH
                || pin.length() > PIN_MAX_LENGTH) {
            return false;
        }
        return storeHash(context, KEY_PIN_HASH, pin);
    }

    /** Constant-time comparison against the stored salted hash. */
    public static boolean verifyPin(Context context, String pin) {
        return verifyHash(getPinHash(context), pin);
    }

    public static boolean hasMaster(Context context) {
        return !TextUtils.isEmpty(getMasterHash(context));
    }

    public static String getMasterHash(Context context) {
        return Settings.Secure.getStringForUser(context.getContentResolver(),
                KEY_MASTER_HASH, UserHandle.USER_CURRENT);
    }

    /** Stores a new master password as salted SHA-256. */
    public static boolean setMaster(Context context, String master) {
        if (master == null || master.length() < MASTER_MIN_LENGTH
                || master.length() > MASTER_MAX_LENGTH) {
            return false;
        }
        return storeHash(context, KEY_MASTER_HASH, master);
    }

    /** Constant-time comparison against the stored salted hash. */
    public static boolean verifyMaster(Context context, String master) {
        return verifyHash(getMasterHash(context), master);
    }

    /**
     * The master password also works as a password: sensitive actions
     * (change PIN, change master, disable App Lock) accept either.
     */
    public static boolean verifyPinOrMaster(Context context, String entry) {
        return verifyPin(context, entry) || verifyMaster(context, entry);
    }

    /** Disable App Lock: remove PIN, master password and locked apps. */
    public static void clearAll(Context context) {
        ContentResolver resolver = context.getContentResolver();
        Settings.Secure.putStringForUser(resolver, KEY_PIN_HASH, null,
                UserHandle.USER_CURRENT);
        Settings.Secure.putStringForUser(resolver, KEY_MASTER_HASH, null,
                UserHandle.USER_CURRENT);
        Settings.Secure.putStringForUser(resolver, KEY_PACKAGES, null,
                UserHandle.USER_CURRENT);
    }

    private static boolean storeHash(Context context, String key,
            String secret) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String saltHex = toHex(salt);
        String hashHex = sha256Hex(saltHex + ":" + secret);
        if (hashHex == null) {
            return false;
        }
        return Settings.Secure.putStringForUser(context.getContentResolver(),
                key, saltHex + ":" + hashHex, UserHandle.USER_CURRENT);
    }

    private static boolean verifyHash(String stored, String secret) {
        if (TextUtils.isEmpty(stored) || secret == null) {
            return false;
        }
        String[] parts = stored.split(":", 2);
        if (parts.length != 2) {
            return false;
        }
        String candidate = sha256Hex(parts[0] + ":" + secret);
        if (candidate == null) {
            return false;
        }
        return MessageDigest.isEqual(
                candidate.getBytes(StandardCharsets.UTF_8),
                parts[1].getBytes(StandardCharsets.UTF_8));
    }

    public static Set<String> getLockedPackages(Context context) {
        Set<String> result = new LinkedHashSet<>();
        String value = Settings.Secure.getStringForUser(context.getContentResolver(),
                KEY_PACKAGES, UserHandle.USER_CURRENT);
        if (!TextUtils.isEmpty(value)) {
            for (String pkg : value.split(",")) {
                String trimmed = pkg.trim();
                if (!trimmed.isEmpty()) {
                    result.add(trimmed);
                }
            }
        }
        return result;
    }

    public static void setPackageLocked(Context context, String packageName,
            boolean locked) {
        Set<String> packages = getLockedPackages(context);
        if (locked) {
            packages.add(packageName);
        } else {
            packages.remove(packageName);
        }
        Settings.Secure.putStringForUser(context.getContentResolver(),
                KEY_PACKAGES, TextUtils.join(",", packages),
                UserHandle.USER_CURRENT);
    }

    public static boolean isFingerprintEnabled(Context context) {
        return Settings.Secure.getIntForUser(context.getContentResolver(),
                KEY_FINGERPRINT, 1, UserHandle.USER_CURRENT) != 0;
    }

    public static int getRelockMode(Context context) {
        return Settings.Secure.getIntForUser(context.getContentResolver(),
                KEY_RELOCK, RELOCK_EVERY_TIME, UserHandle.USER_CURRENT);
    }

    public static void setRelockMode(Context context, int mode) {
        Settings.Secure.putIntForUser(context.getContentResolver(),
                KEY_RELOCK, mode, UserHandle.USER_CURRENT);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return toHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            return null;
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
