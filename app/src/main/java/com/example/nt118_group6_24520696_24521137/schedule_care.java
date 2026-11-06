package com.example.nt118_group6_24520696_24521137;

import android.content.DialogInterface;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class schedule_care extends Fragment {

    private MaterialCardView cardPet1, cardPet2, cardPet3;
    private TextView tvPet1, tvPet2, tvPet3;
    private LinearLayout dayMon, dayTue, dayWed, dayThu, dayFri, daySat;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_schedule_care, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // 1. Chuyển tab giữa Daily Care và Appointment
        TextView tvTabAppointment = view.findViewById(R.id.tv_tab_appointment);
        if (tvTabAppointment != null) {
            tvTabAppointment.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_schedule_care_to_schedule_meeting)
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

        // 3. Chuyển qua lại giữa các ngày trong tuần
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

        // 4. Tick chọn hoàn thành nhiệm vụ -> Đổi màu nền card
        setupTaskCheckbox(view, R.id.check_task_1, R.id.card_task_1);
        setupTaskCheckbox(view, R.id.check_task_2, R.id.card_task_2);
        setupTaskCheckbox(view, R.id.check_task_3, R.id.card_task_3);
        setupTaskCheckbox(view, R.id.check_task_4, R.id.card_task_4);

        // 5. Nút New Task mở Bottom Sheet (schedule_add)
        View btnNewTask = view.findViewById(R.id.btn_new_task);
        if (btnNewTask != null) {
            btnNewTask.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_schedule_care_to_schedule_add)
            );
        }

        // 6. Nhấn chọn 1 thẻ task để hiển thị Pop-up xóa task
        setupTaskDeleteClick(view, R.id.card_task_1, "Morning Walk & Potty");
        setupTaskDeleteClick(view, R.id.card_task_2, "Morning Feed (150g Kibble)");
        setupTaskDeleteClick(view, R.id.card_task_3, "Water Refill and Check");
        setupTaskDeleteClick(view, R.id.card_task_4, "Afternoon Playtime");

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
        LinearLayout[] days = new LinearLayout[]{dayMon, dayTue, dayWed, dayThu, dayFri, daySat};
        for (LinearLayout d : days) {
            if (d == null) continue;
            d.setBackgroundResource(d == selectedLayout ? R.drawable.bg_gender_selected : R.drawable.bg_calendar_inactive);
        }
    }

    private void setupTaskCheckbox(View view, int checkId, int cardId) {
        CheckBox check = view.findViewById(checkId);
        MaterialCardView card = view.findViewById(cardId);
        if (check != null && card != null) {
            check.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    card.setCardBackgroundColor(Color.parseColor("#E6F4EA")); // Màu nền bg_status_green
                } else {
                    card.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white));
                }
            });
        }
    }

    private void setupTaskDeleteClick(View view, int cardId, String taskTitle) {
        View card = view.findViewById(cardId);
        if (card != null) {
            card.setOnClickListener(v -> showDeleteTaskDialog(taskTitle));
        }
    }

    private void showDeleteTaskDialog(String taskTitle) {
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Delete Task")
                .setMessage("Do you want to delete this task?")
                .setPositiveButton("Delete", (d, which) -> {
                    // Thực hiện thao tác xóa task ở đây
                })
                .setNegativeButton("Cancel", (d, which) -> d.dismiss())
                .create();

        dialog.show();

        Button btnPositive = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        if (btnPositive != null) btnPositive.setTextColor(Color.parseColor("#FF6B5C"));

        Button btnNegative = dialog.getButton(DialogInterface.BUTTON_NEGATIVE);
        if (btnNegative != null) btnNegative.setTextColor(Color.parseColor("#64748B"));
    }
}