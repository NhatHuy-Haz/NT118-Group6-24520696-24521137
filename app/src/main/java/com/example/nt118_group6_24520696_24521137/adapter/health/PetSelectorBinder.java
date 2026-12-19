package com.example.nt118_group6_24520696_24521137.adapter.health;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import com.example.nt118_group6_24520696_24521137.model.health.HealthModels;
import com.google.android.material.card.MaterialCardView;

import java.util.List;
import java.util.Locale;

/** Inflates pet chips using the shared item_select_pet layout. */
public final class PetSelectorBinder {

    public interface OnPetSelectedListener {
        void onPetSelected(HealthModels.Pet pet);
    }

    private PetSelectorBinder() {
    }

    public static void bind(LayoutInflater inflater, LinearLayout container,
                            List<HealthModels.Pet> pets, String selectedPetId,
                            OnPetSelectedListener listener) {
        container.removeAllViews();
        if (pets == null) return;

        android.content.Context context = container.getContext();
        int primaryColor = ContextCompat.getColor(context, R.color.brand_primary);
        int mutedColor = ContextCompat.getColor(context, R.color.stroke_muted);

        for (int index = 0; index < pets.size(); index++) {
            HealthModels.Pet pet = pets.get(index);
            View item = inflater.inflate(R.layout.item_select_pet, container, false);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(container, 44));
            if (index > 0) params.setMarginStart(dp(container, 12));
            item.setLayoutParams(params);

            MaterialCardView card = item.findViewById(R.id.card_pet);
            android.widget.ImageView imgPet = item.findViewById(R.id.img_pet);
            TextView name = item.findViewById(R.id.tv_pet_name);

            name.setText(pet.name.isEmpty()
                    ? context.getString(R.string.health_pet) : pet.name);

            ImageUtils.loadAvatar(context, imgPet, pet.avatarUrl, R.drawable.avatar_default);

            boolean selected = pet.id != null && pet.id.equals(selectedPetId);
            card.setStrokeColor(selected ? primaryColor : mutedColor);
            card.setStrokeWidth(selected ? 4 : 1);

            item.setOnClickListener(v -> {
                if (listener != null) listener.onPetSelected(pet);
            });
            container.addView(item);
        }
    }

    private static int dp(View view, int value) {
        return Math.round(value * view.getResources().getDisplayMetrics().density);
    }
}
