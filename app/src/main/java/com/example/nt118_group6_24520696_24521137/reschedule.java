package com.example.nt118_group6_24520696_24521137;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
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
import java.util.Calendar;
import java.util.Locale;

public class reschedule extends Fragment {

    private MaterialCardView cardPet1, cardPet2;
    private TextView tvPet1, tvPet2;
    private MaterialCardView cardService1, cardService2;
    private TextView tvSelectedDate, tvSelectedTime;
    private MaterialCardView cardDatePicker, cardTimePicker;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_reschedule, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // 1. Ánh xạ View
        cardPet1 = view.findViewById(R.id.card_pet_1);
        cardPet2 = view.findViewById(R.id.card_pet_2);
        tvPet1 = view.findViewById(R.id.tv_pet_1);
        tvPet2 = view.findViewById(R.id.tv_pet_2);

        cardService1 = view.findViewById(R.id.card_service_1);
        cardService2 = view.findViewById(R.id.card_service_2);

        tvSelectedDate = view.findViewById(R.id.tv_selected_date);
        tvSelectedTime = view.findViewById(R.id.tv_selected_time);

        cardDatePicker = view.findViewById(R.id.card_date_picker);
        cardTimePicker = view.findViewById(R.id.card_time_picker);

        // 2. Navigation & Chọn Pet/Service
        view.findViewById(R.id.card_back).setOnClickListener(v ->
                Navigation.findNavController(view).navigateUp());

        if (cardPet1 != null) cardPet1.setOnClickListener(v -> selectPet(true));
        if (cardPet2 != null) cardPet2.setOnClickListener(v -> selectPet(false));

        if (cardService1 != null) cardService1.setOnClickListener(v -> selectService(true));
        if (cardService2 != null) cardService2.setOnClickListener(v -> selectService(false));

        View tvViewAllServices = view.findViewById(R.id.tv_view_all_services);
        if (tvViewAllServices != null) {
            tvViewAllServices.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_booking_to_view_service));
        }

        // 3. Sự kiện DatePicker & TimePicker
        if (cardDatePicker != null) {
            cardDatePicker.setOnClickListener(v -> showDatePicker());
        }

        if (cardTimePicker != null) {
            cardTimePicker.setOnClickListener(v -> showTimePicker());
        }

        // 4. Save Changes Button
        View btnSaveChanges = view.findViewById(R.id.btn_save_changes);
        if (btnSaveChanges != null) {
            btnSaveChanges.setOnClickListener(v -> Navigation.findNavController(view).navigateUp());
        }
    }

    private void selectPet(boolean isPet1) {
        int brandPrimary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int txtPrimary = ContextCompat.getColor(requireContext(), R.color.txt_primary);
        int brandTint = ContextCompat.getColor(requireContext(), R.color.brand_tint);
        int white = ContextCompat.getColor(requireContext(), R.color.white);
        int strokeMuted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);

        if (isPet1) {
            cardPet1.setCardBackgroundColor(brandTint);
            cardPet1.setStrokeColor(brandPrimary);
            if (tvPet1 != null) tvPet1.setTextColor(brandPrimary);

            cardPet2.setCardBackgroundColor(white);
            cardPet2.setStrokeColor(strokeMuted);
            if (tvPet2 != null) tvPet2.setTextColor(txtPrimary);
        } else {
            cardPet2.setCardBackgroundColor(brandTint);
            cardPet2.setStrokeColor(brandPrimary);
            if (tvPet2 != null) tvPet2.setTextColor(brandPrimary);

            cardPet1.setCardBackgroundColor(white);
            cardPet1.setStrokeColor(strokeMuted);
            if (tvPet1 != null) tvPet1.setTextColor(txtPrimary);
        }
    }

    private void selectService(boolean isService1) {
        int brandPrimary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int brandTint = ContextCompat.getColor(requireContext(), R.color.brand_tint);
        int white = ContextCompat.getColor(requireContext(), R.color.white);
        int strokeMuted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);

        if (isService1) {
            cardService1.setCardBackgroundColor(brandTint);
            cardService1.setStrokeColor(brandPrimary);
            cardService1.setStrokeWidth(4);

            cardService2.setCardBackgroundColor(white);
            cardService2.setStrokeColor(strokeMuted);
            cardService2.setStrokeWidth(2);
        } else {
            cardService2.setCardBackgroundColor(brandTint);
            cardService2.setStrokeColor(brandPrimary);
            cardService2.setStrokeWidth(4);

            cardService1.setCardBackgroundColor(white);
            cardService1.setStrokeColor(strokeMuted);
            cardService1.setStrokeWidth(2);
        }
    }

    private void showDatePicker() {
        Calendar calendar = Calendar.getInstance();
        DatePickerDialog datePickerDialog = new DatePickerDialog(requireContext(),
                (v, year, month, dayOfMonth) -> {
                    String selectedDate = String.format(Locale.getDefault(), "%02d/%02d/%d", dayOfMonth, month + 1, year);
                    if (tvSelectedDate != null) {
                        tvSelectedDate.setText(selectedDate);
                    }
                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));
        datePickerDialog.show();
    }

    private void showTimePicker() {
        Calendar calendar = Calendar.getInstance();
        int hour = calendar.get(Calendar.HOUR_OF_DAY);
        int minute = calendar.get(Calendar.MINUTE);

        TimePickerDialog timePickerDialog = new TimePickerDialog(
                requireContext(),
                (v, selectedHour, selectedMinute) -> {
                    String amPm = selectedHour >= 12 ? "PM" : "AM";
                    int formattedHour = selectedHour % 12;
                    if (formattedHour == 0) formattedHour = 12;

                    String formattedTime = String.format(Locale.getDefault(), "%02d:%02d %s", formattedHour, selectedMinute, amPm);
                    if (tvSelectedTime != null) {
                        tvSelectedTime.setText(formattedTime);
                    }
                }, hour, minute, false);

        timePickerDialog.show();
    }
}