package com.example.nt118_group6_24520696_24521137.feature.booking;

import com.example.nt118_group6_24520696_24521137.R;
import android.app.Dialog;
import android.graphics.Color;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.bumptech.glide.Glide;
import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.CancelAppointmentRequest;
import com.example.nt118_group6_24520696_24521137.data.repository.AppointmentRepository;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.radiobutton.MaterialRadioButton;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class cancel extends BottomSheetDialogFragment {

    private MaterialRadioButton r1, r2, r3, r4;
    private View opt1, opt2, opt3, opt4;

    private String appointmentId;
    private String bookingCode;
    private String clinicName;
    private double totalPrice;
    private String clinicAvatarUrl;
    private String appointmentDate;
    private String appointmentTime;
    private String paymentMethod;

    private AppointmentRepository appointmentRepository;

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog instanceof BottomSheetDialog) {
            BottomSheetDialog bottomSheetDialog = (BottomSheetDialog) dialog;
            FrameLayout bottomSheet = bottomSheetDialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                bottomSheet.setBackgroundResource(android.R.color.transparent);
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);

                DisplayMetrics displayMetrics = new DisplayMetrics();
                requireActivity().getWindowManager().getDefaultDisplay().getMetrics(displayMetrics);
                int maxHeight = (int) (displayMetrics.heightPixels * 0.75);

                ViewGroup.LayoutParams layoutParams = bottomSheet.getLayoutParams();
                layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                bottomSheet.setLayoutParams(layoutParams);

                behavior.setMaxHeight(maxHeight);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_cancel, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        appointmentRepository = AppointmentRepository.getInstance(requireContext());

        // 1. Đọc dữ liệu lịch hẹn từ arguments
        if (getArguments() != null) {
            appointmentId = getArguments().getString("appointmentId");
            bookingCode = getArguments().getString("bookingCode");
            clinicName = getArguments().getString("clinicName");
            totalPrice = getArguments().getDouble("totalPrice", 0.0);
            clinicAvatarUrl = getArguments().getString("clinicAvatarUrl");
            appointmentDate = getArguments().getString("appointmentDate");
            appointmentTime = getArguments().getString("appointmentTime");
            paymentMethod = getArguments().getString("paymentMethod");
        }

        // 2. Ánh xạ View
        TextView tvClinicName = view.findViewById(R.id.tv_context_clinic);
        TextView tvCode = view.findViewById(R.id.tv_context_id);
        TextView tvRefundAmount = view.findViewById(R.id.tv_refund_amount);
        TextView tvRefundMethod = view.findViewById(R.id.tv_refund_method);
        MaterialCardView cardPolicy = view.findViewById(R.id.card_policy);
        TextView tvPolicy = view.findViewById(R.id.tv_policy);
        ImageView imgClinicThumb = view.findViewById(R.id.img_clinic_thumb);

        if (clinicName != null && tvClinicName != null) {
            tvClinicName.setText(clinicName);
        }
        if (bookingCode != null && tvCode != null) {
            tvCode.setText(bookingCode.startsWith("#") ? bookingCode : "#" + bookingCode);
        }

        // 3. Tự động tính khoảng thời gian còn lại (hoursDiff) để tính Refund Amount & đổi banner theo 3 trường hợp
        double hoursDiff = calculateHoursDiff(appointmentDate, appointmentTime);
        double refundAmount;
        String policyText;

        if (hoursDiff >= 24.0) {
            // Trường hợp 1 (hoursDiff >= 24 giờ): Hoàn 100%, banner nền xanh lá nhạt, chữ xanh lá
            refundAmount = totalPrice;
            policyText = "Free cancellation if canceled 24h in advance.";
            if (cardPolicy != null) cardPolicy.setCardBackgroundColor(Color.parseColor("#E2F2E9"));
            if (tvPolicy != null) tvPolicy.setTextColor(Color.parseColor("#15803D"));
        } else if (hoursDiff >= 2.0) {
            // Trường hợp 2 (2 <= hoursDiff < 24 giờ): Hoàn 70% (trừ 30% phí), banner nền cam nhạt, chữ cam
            refundAmount = Math.round(totalPrice * 70.0) / 100.0;
            policyText = "30% cancellation fee applies within 24h.";
            if (cardPolicy != null) cardPolicy.setCardBackgroundColor(Color.parseColor("#FEF3C7"));
            if (tvPolicy != null) tvPolicy.setTextColor(Color.parseColor("#D97706"));
        } else {
            // Trường hợp 3 (hoursDiff < 2 giờ): Hoàn $0.00, banner nền đỏ nhạt, chữ đỏ
            refundAmount = 0.0;
            policyText = "Non-refundable within 2h of appointment.";
            if (cardPolicy != null) cardPolicy.setCardBackgroundColor(Color.parseColor("#FEE2E2"));
            if (tvPolicy != null) tvPolicy.setTextColor(Color.parseColor("#DC2626"));
        }

        // Hiển thị Refund Amount
        if (tvRefundAmount != null) {
            tvRefundAmount.setText(String.format(Locale.US, "$%.2f", refundAmount));
        }

        // Hiển thị Refund Method đúng bằng paymentMethod của lịch hẹn đó
        if (tvRefundMethod != null) {
            tvRefundMethod.setText(paymentMethod != null && !paymentMethod.trim().isEmpty() ? paymentMethod : "Pay at Clinic");
        }

        if (tvPolicy != null) {
            tvPolicy.setText(policyText);
        }

        if (imgClinicThumb != null && clinicAvatarUrl != null && !clinicAvatarUrl.trim().isEmpty()) {
            Glide.with(this)
                    .load(ImageUtils.fullUrl(clinicAvatarUrl))
                    .centerCrop()
                    .placeholder(R.drawable.bg_track_schedule)
                    .into(imgClinicThumb);
        }

        // 4. Lựa chọn lý do hủy
        r1 = view.findViewById(R.id.radio_reason_1);
        r2 = view.findViewById(R.id.radio_reason_2);
        r3 = view.findViewById(R.id.radio_reason_3);
        r4 = view.findViewById(R.id.radio_reason_4);

        opt1 = view.findViewById(R.id.option_reason_1);
        opt2 = view.findViewById(R.id.option_reason_2);
        opt3 = view.findViewById(R.id.option_reason_3);
        opt4 = view.findViewById(R.id.option_reason_4);

        opt1.setOnClickListener(v -> selectReason(1));
        opt2.setOnClickListener(v -> selectReason(2));
        opt3.setOnClickListener(v -> selectReason(3));
        opt4.setOnClickListener(v -> selectReason(4));

        selectReason(1); // Mặc định chọn lý do 1

        view.findViewById(R.id.btn_keep_appointment).setOnClickListener(v -> dismiss());

        // 5. Xác nhận hủy lịch hẹn
        View btnConfirm = view.findViewById(R.id.btn_confirm_cancellation);
        btnConfirm.setOnClickListener(v -> {
            if (appointmentId == null || appointmentId.isEmpty()) {
                dismiss();
                return;
            }

            String reason = "Schedule conflict";
            if (r2.isChecked()) reason = "Appointment no longer needed";
            else if (r3.isChecked()) reason = "Want to switch to another clinic or service";
            else if (r4.isChecked()) reason = "Other reasons";

            btnConfirm.setEnabled(false);
            appointmentRepository.cancelAppointment(appointmentId, new CancelAppointmentRequest(reason), res -> {
                if (!isAdded()) return;

                if (res != null && res.isSuccess()) {
                    Toast.makeText(requireContext(), "Appointment cancelled successfully!", Toast.LENGTH_SHORT).show();
                    Bundle result = new Bundle();
                    result.putBoolean("reload_needed", true);
                    getParentFragmentManager().setFragmentResult("appointment_cancelled_key", result);
                    dismissAllowingStateLoss();
                } else {
                    btnConfirm.setEnabled(true);
                    String msg = res != null && res.getMessage() != null ? res.getMessage() : "Failed to cancel appointment";
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private double calculateHoursDiff(String dateStr, String timeStr) {
        if (dateStr == null || timeStr == null || dateStr.trim().isEmpty() || timeStr.trim().isEmpty()) {
            return 999.0;
        }
        try {
            String cleanDate = dateStr.trim();
            if (cleanDate.contains("T")) {
                cleanDate = cleanDate.substring(0, cleanDate.indexOf("T"));
            }
            String cleanTime = timeStr.trim();
            if (cleanTime.length() > 5) cleanTime = cleanTime.substring(0, 5);

            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
            sdf.setTimeZone(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
            Date targetDate = sdf.parse(cleanDate + " " + cleanTime);
            if (targetDate != null) {
                long nowEpoch = System.currentTimeMillis();
                long targetEpoch = targetDate.getTime();
                return (targetEpoch - nowEpoch) / (1000.0 * 60 * 60);
            }
        } catch (Exception ignored) {}
        return 999.0;
    }

    private void selectReason(int option) {
        r1.setChecked(option == 1);
        r2.setChecked(option == 2);
        r3.setChecked(option == 3);
        r4.setChecked(option == 4);

        opt1.setBackgroundResource(option == 1 ? R.drawable.bg_status_blue : 0);
        opt2.setBackgroundResource(option == 2 ? R.drawable.bg_status_blue : 0);
        opt3.setBackgroundResource(option == 3 ? R.drawable.bg_status_blue : 0);
        opt4.setBackgroundResource(option == 4 ? R.drawable.bg_status_blue : 0);
    }
}
