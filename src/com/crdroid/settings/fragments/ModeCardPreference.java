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
import android.widget.ImageView;
import android.widget.TextView;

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
    private static final int[] MODE_ICONS = {
            R.drawable.ic_advance_battery_mode,
            R.drawable.ic_advance_balance,
            R.drawable.ic_advance_rocket,
            R.drawable.ic_advance_gamepad,
    };
    private static final int[] MODE_LABELS = {
            R.string.advance_mode_battery,
            R.string.advance_mode_balanced,
            R.string.advance_mode_performance,
            R.string.advance_mode_gaming,
    };
    private static final int[] ICON_IDS = {
            R.id.advance_icon_battery,
            R.id.advance_icon_balanced,
            R.id.advance_icon_performance,
            R.id.advance_icon_gaming,
    };
    private static final int[] CHECK_IDS = {
            R.id.advance_check_battery,
            R.id.advance_check_balanced,
            R.id.advance_check_performance,
            R.id.advance_check_gaming,
    };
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
        // Hero card (option 1 UI): current mode name + icon.
        TextView heroMode = (TextView) holder.findViewById(R.id.advance_hero_mode);
        ImageView heroIcon = (ImageView) holder.findViewById(R.id.advance_hero_icon);
        for (int i = 0; i < MODES.length; i++) {
            if (MODES[i].equals(mMode)) {
                if (heroMode != null) {
                    heroMode.setText(getContext().getString(
                            R.string.advance_current_mode,
                            getContext().getString(MODE_LABELS[i])));
                }
                if (heroIcon != null) {
                    heroIcon.setImageResource(MODE_ICONS[i]);
                    heroIcon.setColorFilter(0xFFA8D8FF);
                }
            }
        }
        for (int i = 0; i < CARD_IDS.length; i++) {
            final String mode = MODES[i];
            View card = holder.findViewById(CARD_IDS[i]);
            if (card == null) {
                continue;
            }
            boolean selected = mode.equals(mMode);
            card.setSelected(selected);
            // Mockup: gray icon unselected, light blue + check badge selected.
            ImageView icon = (ImageView) holder.findViewById(ICON_IDS[i]);
            if (icon != null) {
                icon.setColorFilter(selected ? 0xFF8FC1FF : 0xFF8A919E);
            }
            View check = holder.findViewById(CHECK_IDS[i]);
            if (check != null) {
                check.setVisibility(selected ? View.VISIBLE : View.GONE);
            }
            card.setOnClickListener(v -> {
                if (mListener != null && !mode.equals(mMode)) {
                    mListener.onModeSelected(mode);
                }
            });
        }
    }
}
