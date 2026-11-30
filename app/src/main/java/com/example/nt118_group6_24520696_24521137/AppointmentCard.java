package com.example.nt118_group6_24520696_24521137;

import android.view.View;
import android.widget.TextView;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import java.text.SimpleDateFormat;
import java.util.Locale;

final class AppointmentCard {
    static void bind(View card, AppointmentDto appointment) {
        card.setTag(appointment.id);
        TextView title = card.findViewById(R.id.tv_appointment_title);
        TextView clinic = card.findViewById(R.id.tv_appointment_clinic);
        TextView date = card.findViewById(R.id.tv_appointment_date);
        TextView time = card.findViewById(R.id.tv_appointment_time);
        title.setText(appointment.getPetName() + " - " + appointment.getServiceName());
        clinic.setText(appointment.getClinicName() + "\n" + appointment.getClinicAddress());
        date.setText(formatDate(appointment.getAppointmentDate()));
        time.setText(formatTime(appointment.getAppointmentTime()));
    }

    private static String formatDate(String value) {
        try {
            return new SimpleDateFormat("MMM d, yyyy", Locale.US)
                    .format(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(value));
        } catch (Exception ignored) {
            return value == null ? "" : value;
        }
    }

    private static String formatTime(String value) {
        try {
            return new SimpleDateFormat("h:mm a", Locale.US).format(new SimpleDateFormat("HH:mm", Locale.US).parse(value));
        } catch (Exception ignored) {
            return value == null ? "" : value;
        }
    }

}
