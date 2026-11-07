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
import com.google.android.material.card.MaterialCardView;

public class home extends Fragment {

    private MaterialCardView cardPet1, cardPet2, cardPet3;
    private TextView tvPet1, tvPet2, tvPet3;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Ánh xạ các thẻ Pet
        cardPet1 = view.findViewById(R.id.card_pet_1);
        cardPet2 = view.findViewById(R.id.card_pet_2);
        cardPet3 = view.findViewById(R.id.card_pet_3);

        tvPet1 = view.findViewById(R.id.tv_pet_1);
        tvPet2 = view.findViewById(R.id.tv_pet_2);
        tvPet3 = view.findViewById(R.id.tv_pet_3);

        // Sự kiện chuyển qua lại giữa các thẻ động vật
        if (cardPet1 != null) cardPet1.setOnClickListener(v -> selectPet(1));
        if (cardPet2 != null) cardPet2.setOnClickListener(v -> selectPet(2));
        if (cardPet3 != null) cardPet3.setOnClickListener(v -> selectPet(3));

        // View All (cùng dòng với Today’s Care) -> chuyển sang schedule_care screen
        View tvViewAllCare = view.findViewById(R.id.tv_view_all_care);
        if (tvViewAllCare != null) {
            tvViewAllCare.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_home_to_schedule_care)
            );
        }

        // View All (cùng dòng với Upcoming Schedule) -> chuyển sang schedule_meeting screen
        View tvViewAllUpcoming = view.findViewById(R.id.tv_view_all_upcoming);
        if (tvViewAllUpcoming != null) {
            tvViewAllUpcoming.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_home_to_schedule_meeting)
            );
        }
        selectPet(1);

        View btnPawly = view.findViewById(R.id.card_ai_assistant);
        if (btnPawly != null) {
            btnPawly.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_home_to_home_chat)
            );
        }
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
            if (tvs[i] != null) {
                tvs[i].setTextColor(isSelected ? txtPrimary : txtSecondary);
            }
        }
    }
}