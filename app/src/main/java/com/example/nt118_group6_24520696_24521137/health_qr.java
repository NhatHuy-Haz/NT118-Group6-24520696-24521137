package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

public class health_qr extends Fragment {

    private MaterialCardView cardPet1, cardPet2, cardPet3;
    private TextView tvPet1, tvPet2, tvPet3;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_health_qr, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // 1. Nút Back quay lại màn hình trước
        View btnBack = view.findViewById(R.id.btn_back);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(view).navigateUp());
        }

        // 2. Nút Lưu Mã QR
        MaterialButton btnSaveQr = view.findViewById(R.id.btn_save_qr);
        if (btnSaveQr != null) {
            btnSaveQr.setOnClickListener(v ->
                    Toast.makeText(requireContext(), "QR Code Saved to Gallery", Toast.LENGTH_SHORT).show()
            );
        }

        // 3. Chọn Pet Chips
        cardPet1 = view.findViewById(R.id.card_pet_1);
        cardPet2 = view.findViewById(R.id.card_pet_2);
        cardPet3 = view.findViewById(R.id.card_pet_3);
        tvPet1 = view.findViewById(R.id.tv_pet_1);
        tvPet2 = view.findViewById(R.id.tv_pet_2);
        tvPet3 = view.findViewById(R.id.tv_pet_3);

        if (cardPet1 != null) cardPet1.setOnClickListener(v -> selectPet(1));
        if (cardPet2 != null) cardPet2.setOnClickListener(v -> selectPet(2));
        if (cardPet3 != null) cardPet3.setOnClickListener(v -> selectPet(3));

        selectPet(1);
    }

    private void selectPet(int petIndex) {
        int brandPrimary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int strokeMuted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        int txtPrimary = ContextCompat.getColor(requireContext(), R.color.txt_primary);
        int txtSecondary = ContextCompat.getColor(requireContext(), R.color.txt_secondary);

        MaterialCardView[] cards = new MaterialCardView[]{cardPet1, cardPet2, cardPet3};
        TextView[] tvs = new TextView[]{tvPet1, tvPet2, tvPet3};

        for (int i = 0; i < cards.length; i++) {
            if (cards[i] == null) continue;
            boolean isSelected = (i + 1 == petIndex);

            cards[i].setStrokeColor(isSelected ? brandPrimary : strokeMuted);
            cards[i].setStrokeWidth(isSelected ? 4 : 2);
            if (tvs[i] != null) tvs[i].setTextColor(isSelected ? txtPrimary : txtSecondary);
        }
    }
}