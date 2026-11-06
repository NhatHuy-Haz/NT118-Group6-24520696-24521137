package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.android.material.card.MaterialCardView;

public class schedule_meeting extends Fragment {

    private MaterialCardView cardPet1, cardPet2, cardPet3;
    private TextView tvPet1, tvPet2, tvPet3;
    private LinearLayout dayMon, dayTue, dayWed, dayThu, dayFri, daySat;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_schedule_meeting, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // 1. Chuyển tab quay lại Daily Care
        TextView tvTabDaily = view.findViewById(R.id.tv_tab_daily);
        if (tvTabDaily != null) {
            tvTabDaily.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_schedule_meeting_to_schedule_care)
            );
        }

        // 2. Chuyển qua lại giữa các thẻ động vật
        cardPet1 = view.findViewById(R.id.card_pet_1);
        cardPet2 = view.findViewById(R.id.card_pet_2);
        cardPet3 = view.findViewById(R.id.card_pet_3);
        tvPet1 = view.findViewById(R.id.tv_pet_1);
        tvPet2 = view.findViewById(R.id.tv_pet_2);
        tvPet3 = view.findViewById(R.id.tv_pet_3);

        if (cardPet1 != null) cardPet1.setOnClickListener(v -> selectPet(1));
        if (cardPet2 != null) cardPet2.setOnClickListener(v -> selectPet(2));
        if (cardPet3 != null) cardPet3.setOnClickListener(v -> selectPet(3));

        // 3. Chuyển qua lại giữa các ngày trong tuần (Bổ sung Thứ 7 - daySat)
        dayMon = view.findViewById(R.id.day_mon);
        dayTue = view.findViewById(R.id.day_tue);
        dayWed = view.findViewById(R.id.day_wed);
        dayThu = view.findViewById(R.id.day_thu);
        dayFri = view.findViewById(R.id.day_fri);
        daySat = view.findViewById(R.id.day_sat);

        if (dayMon != null) dayMon.setOnClickListener(v -> selectDay(dayMon));
        if (dayTue != null) dayTue.setOnClickListener(v -> selectDay(dayTue));
        if (dayWed != null) dayWed.setOnClickListener(v -> selectDay(dayWed));
        if (dayThu != null) dayThu.setOnClickListener(v -> selectDay(dayThu));
        if (dayFri != null) dayFri.setOnClickListener(v -> selectDay(dayFri));
        if (daySat != null) daySat.setOnClickListener(v -> selectDay(daySat));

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

    private void selectDay(LinearLayout selectedLayout) {
        // Đã thêm daySat vào mảng kiểm tra đổi màu background
        LinearLayout[] days = new LinearLayout[]{dayMon, dayTue, dayWed, dayThu, dayFri, daySat};
        for (LinearLayout d : days) {
            if (d == null) continue;
            d.setBackgroundResource(d == selectedLayout ? R.drawable.bg_gender_selected : R.drawable.bg_calendar_inactive);
        }
    }
}