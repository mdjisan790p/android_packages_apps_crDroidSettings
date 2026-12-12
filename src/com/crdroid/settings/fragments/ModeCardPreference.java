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

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;

/**
 * Advance user Mode selector: four selectable cards in a row
 * (Battery / Balanced / Performance / Gaming). Selected card is
 * highlighted via state_selected on the card background selector.
 * Tap handling and applying the mode stay in AdvanceUserSettings.
 */
public class ModeCardPreference extends Preference {

    public interface OnModeSelectedListener {
        void onModeSelected(String mode);
    }

    private static final String[] MODES = {"battery", "balanced", "performance", "gaming"};
    private static final int[] CARD_IDS = {
            R.id.advance_card_battery,
            R.id.advance_card_balanced,
            R.id.advance_card_performance,
            R.id.advance_card_gaming,
    };

    private String mMode = "balanced";
    private OnModeSelectedListener mListener;

    public ModeCardPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.advance_mode_cards);
        setSelectable(false);
    }

    public void setOnModeSelectedListener(OnModeSelectedListener listener) {
        mListener = listener;
    }

    public void setMode(String mode) {
        mMode = mode;
        notifyChanged();
    }

    public String getMode() {
        return mMode;
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        for (int i = 0; i < CARD_IDS.length; i++) {
            final String mode = MODES[i];
            View card = holder.findViewById(CARD_IDS[i]);
            if (card == null) {
                continue;
            }
            card.setSelected(mode.equals(mMode));
            card.setOnClickListener(v -> {
                if (mListener != null && !mode.equals(mMode)) {
                    mListener.onModeSelected(mode);
                }
            });
        }
    }
}
