package com.example.nt118_group6_24520696_24521137.feature.health;

import com.example.nt118_group6_24520696_24521137.R;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.example.nt118_group6_24520696_24521137.data.repository.PetRepository;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import java.util.ArrayList;
import java.util.List;
import com.example.nt118_group6_24520696_24521137.data.ImageUtils;

public class health_qr extends Fragment {
    private LinearLayout petContainer;
    private TextView petName, petId;
    private List<PetDto> pets = new ArrayList<>();
    private List<MaterialCardView> petCards = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_health_qr, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);

        View back = view.findViewById(R.id.btn_back);
        if (back != null) {
            back.setOnClickListener(v -> Navigation.findNavController(view).navigateUp());
        }

        MaterialButton save = view.findViewById(R.id.btn_save_qr);
        if (save != null) {
            save.setOnClickListener(v ->
                    Toast.makeText(requireContext(), "QR Code Saved to Gallery", Toast.LENGTH_SHORT).show());
        }

        petContainer = view.findViewById(R.id.layout_pets);
        petName = view.findViewById(R.id.tv_pet_name);
        petId = view.findViewById(R.id.tv_pet_id);
        loadPets();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void loadPets() {
        new PetRepository(requireContext()).list(result -> {
            if (!isAdded() || !result.isSuccess() || result.getData() == null) return;
            pets = result.getData();
            if (petContainer == null) return;
            renderPetChips();
            if (!pets.isEmpty()) selectPet(0);
        });
    }

    /** Vẽ pet chip giống hệt pet card ở màn home (không có chip "All"). */
    private void renderPetChips() {
        petContainer.removeAllViews();
        petContainer.setOrientation(LinearLayout.HORIZONTAL);
        petCards = new ArrayList<>();

        int white = ContextCompat.getColor(requireContext(), R.color.white);
        int muted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        int secondary = ContextCompat.getColor(requireContext(), R.color.txt_secondary);
        Typeface font = ResourcesCompat.getFont(requireContext(), R.font.figtree);

        for (int i = 0; i < pets.size(); i++) {
            final int index = i;
            PetDto pet = pets.get(i);

            // Card ngoài: cao 44dp, bo 24dp, viền mảnh
            MaterialCardView card = new MaterialCardView(requireContext());
            card.setCardBackgroundColor(white);
            card.setRadius(dp(24));
            card.setCardElevation(0);
            card.setStrokeColor(muted);
            card.setStrokeWidth(2);

            // Hàng ngang: avatar tròn + tên
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), 0, dp(12), 0);

            MaterialCardView avatar = new MaterialCardView(requireContext());
            avatar.setRadius(dp(16));
            avatar.setCardElevation(0);
            ImageView image = new ImageView(requireContext());
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setContentDescription(null);

// Load avatar của pet, dùng ảnh mặc định nếu không có hoặc tải ảnh thất bại.
            ImageUtils.loadAvatar(
                    requireContext(),
                    image,
                    pet.avatar_url,
                    R.drawable.avatar_default
            );

            avatar.addView(image, new ViewGroup.LayoutParams(-1, -1));
            row.addView(avatar, new LinearLayout.LayoutParams(dp(32), dp(32)));

            TextView name = new TextView(requireContext());
            name.setText(pet.name);
            name.setTextSize(14);
            name.setTextColor(secondary);
            if (font != null) name.setTypeface(font);
            LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(-2, -2);
            nameParams.setMarginStart(dp(8));
            row.addView(name, nameParams);

            card.addView(row, new ViewGroup.LayoutParams(-2, -1));

            // Khoảng cách 12dp giữa các chip
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(44));
            params.setMargins(0, 0, i == pets.size() - 1 ? 0 : dp(12), 0);
            petContainer.addView(card, params);

            card.setOnClickListener(v -> selectPet(index));
            petCards.add(card);
        }
    }

    private void selectPet(int index) {
        if (index < 0 || index >= pets.size()) return;
        PetDto pet = pets.get(index);
        stylePetCards(index);
        if (petName != null) petName.setText(pet.name == null ? "" : pet.name);
        if (petId != null) petId.setText(pet.id == null ? "" : "Pet ID: " + pet.id);
    }

    private void stylePetCards(int selected) {
        int primary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int muted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        for (int i = 0; i < petCards.size(); i++) {
            petCards.get(i).setStrokeColor(i == selected ? primary : muted);
            petCards.get(i).setStrokeWidth(i == selected ? 4 : 2);
        }
    }
}