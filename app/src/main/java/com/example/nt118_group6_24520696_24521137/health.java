package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

public class health extends Fragment {

    private MaterialCardView cardPet1, cardPet2, cardPet3;
    private TextView tvPet1, tvPet2, tvPet3;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_health, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // 1. Chuyển sang màn hình Show QR
        MaterialButton btnShowQr = view.findViewById(R.id.btn_show_qr);
        if (btnShowQr != null) {
            btnShowQr.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_health_to_health_qr)
            );
        }

        // 2. Chuyển sang màn hình Health Test khi nhấp vào Card hồ sơ bệnh án
        View layoutRecords = view.findViewById(R.id.layout_records);
        if (layoutRecords != null) {
            for (int i = 0; i < ((ViewGroup) layoutRecords).getChildCount(); i++) {
                View recordCard = ((ViewGroup) layoutRecords).getChildAt(i);
                recordCard.setOnClickListener(v ->
                        Navigation.findNavController(view).navigate(R.id.action_health_to_health_test)
                );
            }
        }

        // 3. Quản lý chọn Pet Chips
        cardPet1 = view.findViewById(R.id.card_pet_1);
        cardPet2 = view.findViewById(R.id.card_pet_2);
        cardPet3 = view.findViewById(R.id.card_pet_3);
        tvPet1 = view.findViewById(R.id.tv_pet_1);
        tvPet2 = view.findViewById(R.id.tv_pet_2);
        tvPet3 = view.findViewById(R.id.tv_pet_3);

        if (cardPet1 != null) cardPet1.setOnClickListener(v -> selectPet(1));
        if (cardPet2 != null) cardPet2.setOnClickListener(v -> selectPet(2));
        if (cardPet3 != null) cardPet3.setOnClickListener(v -> selectPet(3));

        selectPet(1); // Chọn mặc định thú cún đầu tiên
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