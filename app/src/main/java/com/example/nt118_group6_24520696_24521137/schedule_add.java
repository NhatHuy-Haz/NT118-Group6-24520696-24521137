package com.example.nt118_group6_24520696_24521137;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.card.MaterialCardView;

import java.util.Calendar;
import java.util.Locale;

public class schedule_add extends BottomSheetDialogFragment {

    private MaterialCardView cardChipPet1, cardChipPet2;
    private TextView tvChipPet1, tvChipPet2;
    private EditText etTaskName, etDate, etTime;
    private AutoCompleteTextView etFrequency;

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog instanceof BottomSheetDialog) {
            BottomSheetDialog bottomSheetDialog = (BottomSheetDialog) dialog;
            FrameLayout bottomSheet = bottomSheetDialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                // Tắt nền mặc định của container dialog để không bị lộ dải khoảng trống bên dưới
                bottomSheet.setBackgroundResource(android.R.color.transparent);

                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                // Giữ trạng thái bám đáy vừa khít nội dung
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_schedule_add, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // 1. Chọn Pet (Mochi / Luna)
        cardChipPet1 = view.findViewById(R.id.card_chip_pet1);
        cardChipPet2 = view.findViewById(R.id.card_chip_pet2);
        tvChipPet1 = view.findViewById(R.id.tv_chip_pet1);
        tvChipPet2 = view.findViewById(R.id.tv_chip_pet2);

        if (cardChipPet1 != null) cardChipPet1.setOnClickListener(v -> selectPetChip(1));
        if (cardChipPet2 != null) cardChipPet2.setOnClickListener(v -> selectPetChip(2));

        // Mặc định chọn Pet 1
        selectPetChip(1);

        // 2. Ánh xạ các ô nhập liệu
        etTaskName = view.findViewById(R.id.et_task_name);
        etDate = view.findViewById(R.id.et_date);
        etTime = view.findViewById(R.id.et_time);
        etFrequency = view.findViewById(R.id.et_frequency);

        // 3. DatePicker cho ô Date
        if (etDate != null) {
            etDate.setOnClickListener(v -> showDatePickerDialog());
        }

        // 4. TimePicker cho ô Time
        if (etTime != null) {
            etTime.setOnClickListener(v -> showTimePickerDialog());
        }

        // 5. Cấu hình Dropdown Menu cho Frequency
        if (etFrequency != null) {
            String[] frequencyOptions = new String[]{"Once", "Every day", "Every week", "Every month"};
            ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, frequencyOptions);
            etFrequency.setAdapter(adapter);
        }

        // 6. Sự kiện click đóng sheet & lưu task
        View cardClose = view.findViewById(R.id.card_close);
        if (cardClose != null) cardClose.setOnClickListener(v -> dismiss());

        View btnAddTask = view.findViewById(R.id.btn_add_task);
        if (btnAddTask != null) {
            btnAddTask.setOnClickListener(v -> {
                String taskName = etTaskName != null ? etTaskName.getText().toString().trim() : "";
                if (taskName.isEmpty()) {
                    Toast.makeText(requireContext(), "Please enter task name", Toast.LENGTH_SHORT).show();
                    return;
                }
                // TODO: Xử lý lưu công việc mới vào database / API tại đây
                dismiss();
            });
        }
    }

    private void selectPetChip(int petIndex) {
        int brandPrimary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int strokeMuted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        int txtPrimary = ContextCompat.getColor(requireContext(), R.color.txt_primary);
        int txtSecondary = ContextCompat.getColor(requireContext(), R.color.txt_secondary);

        if (cardChipPet1 != null && cardChipPet2 != null) {
            if (petIndex == 1) {
                cardChipPet1.setStrokeColor(brandPrimary);
                cardChipPet1.setStrokeWidth(4);
                if (tvChipPet1 != null) tvChipPet1.setTextColor(txtPrimary);

                cardChipPet2.setStrokeColor(strokeMuted);
                cardChipPet2.setStrokeWidth(2);
                if (tvChipPet2 != null) tvChipPet2.setTextColor(txtSecondary);
            } else {
                cardChipPet2.setStrokeColor(brandPrimary);
                cardChipPet2.setStrokeWidth(4);
                if (tvChipPet2 != null) tvChipPet2.setTextColor(txtPrimary);

                cardChipPet1.setStrokeColor(strokeMuted);
                cardChipPet1.setStrokeWidth(2);
                if (tvChipPet1 != null) tvChipPet1.setTextColor(txtSecondary);
            }
        }
    }

    private void showDatePickerDialog() {
        Calendar calendar = Calendar.getInstance();
        int year = calendar.get(Calendar.YEAR);
        int month = calendar.get(Calendar.MONTH);
        int day = calendar.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog datePickerDialog = new DatePickerDialog(requireContext(),
                (v, selectedYear, selectedMonth, selectedDay) -> {
                    String formattedDate = String.format(Locale.getDefault(), "%02d/%02d/%d", selectedDay, selectedMonth + 1, selectedYear);
                    etDate.setText(formattedDate);
                }, year, month, day);

        datePickerDialog.show();
    }

    private void showTimePickerDialog() {
        Calendar calendar = Calendar.getInstance();
        int hour = calendar.get(Calendar.HOUR_OF_DAY);
        int minute = calendar.get(Calendar.MINUTE);

        TimePickerDialog timePickerDialog = new TimePickerDialog(requireContext(),
                (view, hourOfDay, minuteOfHour) -> {
                    String amPm = hourOfDay >= 12 ? "PM" : "AM";
                    int formattedHour = hourOfDay % 12;
                    if (formattedHour == 0) formattedHour = 12;
                    String formattedTime = String.format(Locale.getDefault(), "%02d:%02d %s", formattedHour, minuteOfHour, amPm);
                    etTime.setText(formattedTime);
                }, hour, minute, false);

        timePickerDialog.show();
    }
}