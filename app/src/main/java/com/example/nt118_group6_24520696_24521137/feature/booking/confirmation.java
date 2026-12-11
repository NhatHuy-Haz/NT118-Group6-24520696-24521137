package com.example.nt118_group6_24520696_24521137.feature.booking;

import com.example.nt118_group6_24520696_24521137.R;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class confirmation extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_confirmation, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TextView tvBookingId = view.findViewById(R.id.tv_summary_booking_id);
        TextView tvOwner = view.findViewById(R.id.tv_summary_owner);
        TextView tvEmail = view.findViewById(R.id.tv_summary_email);
        TextView tvClinic = view.findViewById(R.id.tv_summary_clinic);
        TextView tvPetName = view.findViewById(R.id.tv_summary_pet_name);
        TextView tvService = view.findViewById(R.id.tv_summary_service);
        TextView tvDateTime = view.findViewById(R.id.tv_summary_datetime);
        TextView tvPaymentMethod = view.findViewById(R.id.tv_summary_payment_method);

        if (getArguments() != null) {
            String bookingId = getArguments().getString("bookingId");
            String owner = getArguments().getString("customerName");
            String email = getArguments().getString("customerEmail");
            String clinic = getArguments().getString("clinicName");
            String pet = getArguments().getString("petName");
            String service = getArguments().getString("serviceName");
            String date = getArguments().getString("appointmentDate");
            String time = getArguments().getString("appointmentTime");
            String paymentMethod = getArguments().getString("paymentMethod");

            if (tvBookingId != null && bookingId != null && !bookingId.isEmpty()) {
                tvBookingId.setText(bookingId.startsWith("#") ? bookingId : "#" + bookingId);
            }
            if (tvOwner != null && owner != null && !owner.isEmpty()) {
                tvOwner.setText(owner);
            }
            if (tvEmail != null && email != null && !email.isEmpty()) {
                tvEmail.setText(email);
            }
            if (tvClinic != null && clinic != null && !clinic.isEmpty()) {
                tvClinic.setText(clinic);
            }
            if (tvPetName != null && pet != null && !pet.isEmpty()) {
                tvPetName.setText(pet);
            }
            if (tvService != null && service != null && !service.isEmpty()) {
                tvService.setText(service);
            }
            if (tvDateTime != null) {
                tvDateTime.setText(formatDateTime(date, time));
            }
            if (tvPaymentMethod != null && paymentMethod != null && !paymentMethod.isEmpty()) {
                tvPaymentMethod.setText(paymentMethod);
            }
        }

        view.findViewById(R.id.btn_view_appointment).setOnClickListener(v -> {
            try {
                Navigation.findNavController(view).navigate(R.id.action_confirmation_to_upcoming_appointment);
            } catch (Exception e) {
                try {
                    Navigation.findNavController(view).navigate(R.id.upcoming_appointment);
                } catch (Exception ignored) {}
            }
        });
    }

    private String formatDateTime(String dateStr, String timeStr) {
        if (dateStr == null && timeStr == null) return "";
        String dateFormatted = dateStr != null ? dateStr : "";
        try {
            String clean = dateStr.contains("T") ? dateStr.substring(0, dateStr.indexOf("T")) : dateStr;
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(clean);
            if (d != null) {
                dateFormatted = new SimpleDateFormat("MMM d, yyyy", Locale.US).format(d);
            }
        } catch (Exception ignored) {}

        String timeFormatted = timeStr != null ? timeStr : "";
        try {
            String clean = timeStr.length() > 5 ? timeStr.substring(0, 5) : timeStr;
            Date t = new SimpleDateFormat("HH:mm", Locale.US).parse(clean);
            if (t != null) {
                timeFormatted = new SimpleDateFormat("hh:mm a", Locale.US).format(t);
            }
        } catch (Exception ignored) {}

        return (dateFormatted + (timeFormatted.isEmpty() ? "" : " • " + timeFormatted)).trim();
    }
}
