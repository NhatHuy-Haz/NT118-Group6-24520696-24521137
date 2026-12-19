package com.example.nt118_group6_24520696_24521137.feature.appointment;

import com.example.nt118_group6_24520696_24521137.R;
import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.google.android.material.button.MaterialButton;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AppointmentAdapter extends RecyclerView.Adapter<AppointmentAdapter.AppointmentViewHolder> {

    public interface OnAppointmentActionListener {
        void onReschedule(AppointmentDto appointment);
        void onCancel(AppointmentDto appointment);
        void onRebook(AppointmentDto appointment);
        void onReview(AppointmentDto appointment);
    }

    private final List<AppointmentDto> appointmentList = new ArrayList<>();
    private final OnAppointmentActionListener listener;

    public AppointmentAdapter(OnAppointmentActionListener listener) {
        this.listener = listener;
    }

    public void setAppointments(List<AppointmentDto> appointments) {
        appointmentList.clear();
        if (appointments != null) {
            appointmentList.addAll(appointments);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AppointmentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_appointment, parent, false);
        return new AppointmentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AppointmentViewHolder holder, int position) {
        holder.bind(appointmentList.get(position));
    }

    @Override
    public int getItemCount() {
        return appointmentList.size();
    }

    class AppointmentViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvBadgeStatus;
        private final TextView tvAppointmentId;
        private final ImageView imgClinicThumb;
        private final TextView tvClinicName;
        private final TextView tvServiceName;
        private final TextView paymentMethod;
        private final TextView tvAppointmentDateTime;
        private final TextView tvPetName;
        private final MaterialButton btnActionPrimary;
        private final MaterialButton btnActionSecondary;

        public AppointmentViewHolder(@NonNull View itemView) {
            super(itemView);
            tvBadgeStatus = itemView.findViewById(R.id.tv_badge_status);
            tvAppointmentId = itemView.findViewById(R.id.tv_appointment_id);
            imgClinicThumb = itemView.findViewById(R.id.img_clinic_thumb);
            tvClinicName = itemView.findViewById(R.id.tv_clinic_name);
            paymentMethod = itemView.findViewById(R.id.tv_payment_method);
            tvServiceName = itemView.findViewById(R.id.tv_service_name);
            tvAppointmentDateTime = itemView.findViewById(R.id.tv_appointment_datetime);
            tvPetName = itemView.findViewById(R.id.tv_pet_name);
            btnActionPrimary = itemView.findViewById(R.id.btn_action_primary);
            btnActionSecondary = itemView.findViewById(R.id.btn_action_secondary);
        }

        public void bind(AppointmentDto appt) {
            Context context = itemView.getContext();

            // 1. Mã lịch hẹn
            String code = appt.getBookingCode();
            tvAppointmentId.setText(code != null ? "ID: " + code : "");

            // 2. Tên phòng khám & Dịch vụ
            tvClinicName.setText(appt.getClinicName() != null ? appt.getClinicName() : "");
            boolean payAtClinic = "Pay at Clinic".equalsIgnoreCase(appt.getPaymentMethod());
            paymentMethod.setVisibility(payAtClinic ? View.VISIBLE : View.GONE);
            if (payAtClinic) {
                paymentMethod.setText(context.getString(R.string.pay_at_clinic_status, appt.getPaymentStatus()));
            }
            tvServiceName.setText(appt.getServiceName() != null ? appt.getServiceName() : "");

            // 3. Ảnh phòng khám
            String avatarUrl = appt.getClinicAvatarUrl();
            if (avatarUrl != null && !avatarUrl.trim().isEmpty()) {
                Glide.with(context)
                        .load(ImageUtils.fullUrl(avatarUrl))
                        .centerCrop()
                        .placeholder(R.drawable.bg_track_schedule)
                        .into(imgClinicThumb);
            } else {
                imgClinicThumb.setImageResource(R.drawable.bg_track_schedule);
            }

            // 4. Ngày giờ & Tên thú cưng
            tvAppointmentDateTime.setText(formatDateTime(appt.getAppointmentDate(), appt.getAppointmentTime()));
            tvPetName.setText(appt.getPetName() != null ? appt.getPetName() : "");

            // 5. Trạng thái & Action Buttons
            String status = appt.getStatus() != null ? appt.getStatus().toUpperCase(Locale.US) : "UNKNOWN";

            if ("COMPLETED".equals(status)) {
                tvBadgeStatus.setText("COMPLETED");
                tvBadgeStatus.setBackgroundResource(R.drawable.bg_status_green);
                tvBadgeStatus.setTextColor(Color.parseColor("#065F46"));

                btnActionPrimary.setVisibility(View.VISIBLE);
                btnActionPrimary.setEnabled(true);
                btnActionPrimary.setClickable(true);
                btnActionPrimary.setText("Rebook");
                btnActionPrimary.setBackgroundColor(Color.parseColor("#E8F2FC"));
                btnActionPrimary.setTextColor(ContextCompat.getColor(context, R.color.blue_txt));
                btnActionPrimary.setOnClickListener(v -> {
                    if (listener != null) listener.onRebook(appt);
                });

                if (appt.isReviewed()) {
                    btnActionSecondary.setVisibility(View.VISIBLE);
                    btnActionSecondary.setText("Reviewed");
                    btnActionSecondary.setBackgroundColor(Color.parseColor("#F3F4F6"));
                    btnActionSecondary.setTextColor(Color.parseColor("#9CA3AF"));
                    btnActionSecondary.setEnabled(false);
                    btnActionSecondary.setClickable(false);
                } else {
                    btnActionSecondary.setVisibility(View.VISIBLE);
                    btnActionSecondary.setText("Review");
                    btnActionSecondary.setBackgroundColor(Color.parseColor("#FEF3C7"));
                    btnActionSecondary.setTextColor(Color.parseColor("#92400E"));
                    btnActionSecondary.setEnabled(true);
                    btnActionSecondary.setClickable(true);
                    btnActionSecondary.setOnClickListener(v -> {
                        if (listener != null) listener.onReview(appt);
                    });
                }

            } else if ("CANCELLED".equals(status) || appt.starts_at_ms > 0 && appt.starts_at_ms <= System.currentTimeMillis()) {
                boolean cancelled = "CANCELLED".equals(status);
                tvBadgeStatus.setText(status);
                tvBadgeStatus.setBackgroundResource(cancelled ? R.drawable.bg_status_red : R.drawable.bg_status_neutral);
                tvBadgeStatus.setTextColor(cancelled ? Color.parseColor("#991B1B") : ContextCompat.getColor(context, R.color.txt_secondary));

                btnActionPrimary.setVisibility(View.VISIBLE);
                btnActionPrimary.setEnabled(true);
                btnActionPrimary.setClickable(true);
                btnActionPrimary.setText("Rebook");
                btnActionPrimary.setBackgroundColor(Color.parseColor("#E8F2FC"));
                btnActionPrimary.setTextColor(ContextCompat.getColor(context, R.color.blue_txt));
                btnActionPrimary.setOnClickListener(v -> {
                    if (listener != null) listener.onRebook(appt);
                });

                btnActionSecondary.setVisibility(View.GONE);

            } else { // CONFIRMED / PENDING
                tvBadgeStatus.setText(status);
                tvBadgeStatus.setBackgroundResource(R.drawable.bg_status_blue);
                tvBadgeStatus.setTextColor(ContextCompat.getColor(context, R.color.blue_txt));

                btnActionPrimary.setVisibility(View.VISIBLE);
                btnActionPrimary.setEnabled(true);
                btnActionPrimary.setClickable(true);
                btnActionPrimary.setText("Reschedule");
                btnActionPrimary.setBackgroundColor(Color.parseColor("#E8F2FC"));
                btnActionPrimary.setTextColor(ContextCompat.getColor(context, R.color.blue_txt));
                btnActionPrimary.setOnClickListener(v -> {
                    if (listener != null) listener.onReschedule(appt);
                });

                btnActionSecondary.setVisibility(View.VISIBLE);
                btnActionSecondary.setEnabled(true);
                btnActionSecondary.setClickable(true);
                btnActionSecondary.setText("Cancel");
                btnActionSecondary.setBackgroundColor(Color.parseColor("#FEE2E2"));
                btnActionSecondary.setTextColor(ContextCompat.getColor(context, R.color.red_txt));
                btnActionSecondary.setOnClickListener(v -> {
                    if (listener != null) listener.onCancel(appt);
                });
            }
        }

        private String formatDateTime(String dateStr, String timeStr) {
            String dateFormatted = dateStr != null ? dateStr : "";
            try {
                Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateStr);
                if (d != null) {
                    dateFormatted = new SimpleDateFormat("MMM d", Locale.US).format(d);
                }
            } catch (Exception ignored) {}

            String timeFormatted = timeStr != null ? timeStr : "";
            try {
                Date t = new SimpleDateFormat("HH:mm", Locale.US).parse(timeStr.substring(0, 5));
                if (t != null) {
                    timeFormatted = new SimpleDateFormat("hh:mm a", Locale.US).format(t);
                }
            } catch (Exception ignored) {}

            return dateFormatted + ", " + timeFormatted;
        }
    }
}
