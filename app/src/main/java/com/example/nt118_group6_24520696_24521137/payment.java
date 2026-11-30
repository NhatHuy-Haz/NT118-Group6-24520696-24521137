package com.example.nt118_group6_24520696_24521137;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.nt118_group6_24520696_24521137.data.local.SessionManager;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.UserDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.CreatePaymentRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.PaymentResponseDto;
import com.example.nt118_group6_24520696_24521137.data.repository.PaymentRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.ProfileRepository;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.radiobutton.MaterialRadioButton;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class payment extends Fragment {

    private MaterialCardView cardMomo, cardZaloPay;
    private MaterialRadioButton radioMomo, radioZaloPay;
    private MaterialButton btnPayNow;
    private ProgressBar progressBar;

    private String selectedPaymentMethod = null; // Mặc định ban đầu chưa chọn phương thức nào

    private String petId;
    private String clinicId;
    private String serviceId;
    private String appointmentDate;
    private String appointmentTime;
    private String petName;
    private String serviceName;
    private double servicePrice;
    private String clinicName;

    private PaymentRepository paymentRepository;
    private SessionManager sessionManager;

    private String pendingAppointmentId = null;
    private boolean isWaitingPayment = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_payment, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        paymentRepository = PaymentRepository.getInstance(requireContext());
        sessionManager = new SessionManager(requireContext());

        if (getArguments() != null) {
            petId = getArguments().getString("petId");
            clinicId = getArguments().getString("clinicId");
            serviceId = getArguments().getString("serviceId");
            appointmentDate = getArguments().getString("appointmentDate");
            appointmentTime = getArguments().getString("appointmentTime");
            petName = getArguments().getString("petName");
            serviceName = getArguments().getString("serviceName");
            servicePrice = getArguments().getDouble("servicePrice", 0.0);
            clinicName = getArguments().getString("clinicName");
        }

        // 1. Ánh xạ Thông tin khách hàng (Customer Information)
        TextView tvCustomerName = view.findViewById(R.id.tv_customer_name);
        TextView tvCustomerEmail = view.findViewById(R.id.tv_customer_email);
        UserDto currentUser = sessionManager.getUser();
        if (currentUser != null) {
            if (tvCustomerName != null && currentUser.getFullName() != null && !currentUser.getFullName().isEmpty()) {
                tvCustomerName.setText(currentUser.getFullName());
            }
            if (tvCustomerEmail != null && currentUser.getEmail() != null && !currentUser.getEmail().isEmpty()) {
                tvCustomerEmail.setText(currentUser.getEmail());
            }
        }
        // Gọi Profile API để đồng bộ dữ liệu mới nhất nếu còn thiếu
        new ProfileRepository(requireContext()).get(res -> {
            if (res != null && res.isSuccess() && res.getData() != null && isAdded()) {
                UserDto user = res.getData();
                if (tvCustomerName != null && user.getFullName() != null && !user.getFullName().isEmpty()) {
                    tvCustomerName.setText(user.getFullName());
                }
                if (tvCustomerEmail != null && user.getEmail() != null && !user.getEmail().isEmpty()) {
                    tvCustomerEmail.setText(user.getEmail());
                }
            }
        });

        // 2. Ánh xạ Tóm tắt lịch hẹn (Appointment Summary)
        TextView tvSummaryPetName = view.findViewById(R.id.tv_summary_pet_name);
        TextView tvSummaryService = view.findViewById(R.id.tv_summary_service);
        TextView tvSummaryDatetime = view.findViewById(R.id.tv_summary_datetime);

        if (tvSummaryPetName != null && petName != null) {
            tvSummaryPetName.setText(petName);
        }
        if (tvSummaryService != null && serviceName != null) {
            tvSummaryService.setText(serviceName);
        }
        if (tvSummaryDatetime != null) {
            tvSummaryDatetime.setText(formatDateTime(appointmentDate, appointmentTime));
        }

        // 3. Ánh xạ Chi tiết chi phí (Fee Breakdown)
        TextView tvFeeItemName = view.findViewById(R.id.tv_fee_item_name);
        TextView tvFeeItemPrice = view.findViewById(R.id.tv_fee_item_price);
        TextView tvTotalPaymentValue = view.findViewById(R.id.tv_total_payment_value);

        if (tvFeeItemName != null && serviceName != null) {
            tvFeeItemName.setText(serviceName);
        }
        String priceFormatted = String.format(Locale.US, "$%.2f", servicePrice);
        if (tvFeeItemPrice != null) {
            tvFeeItemPrice.setText(priceFormatted);
        }
        if (tvTotalPaymentValue != null) {
            tvTotalPaymentValue.setText(priceFormatted);
        }

        // 4. Ánh xạ Phương thức thanh toán (Payment Method)
        cardMomo = view.findViewById(R.id.card_payment_momo);
        cardZaloPay = view.findViewById(R.id.card_payment_zalopay);
        radioMomo = view.findViewById(R.id.radio_payment_momo);
        radioZaloPay = view.findViewById(R.id.radio_payment_zalopay);
        btnPayNow = view.findViewById(R.id.btn_pay_now);
        progressBar = view.findViewById(R.id.progress_bar);

        View cardBack = view.findViewById(R.id.card_back);
        if (cardBack != null) {
            cardBack.setOnClickListener(v -> Navigation.findNavController(view).navigateUp());
        }

        // Cho phép bấm vào cả card hoặc layout hoặc radio button để chọn MoMo
        View.OnClickListener selectMomoListener = v -> selectPayment("MoMo Wallet");
        if (cardMomo != null) cardMomo.setOnClickListener(selectMomoListener);
        View layoutMomo = view.findViewById(R.id.layout_payment_momo);
        if (layoutMomo != null) layoutMomo.setOnClickListener(selectMomoListener);
        if (radioMomo != null) radioMomo.setOnClickListener(selectMomoListener);

        // Cho phép bấm vào cả card hoặc layout hoặc radio button để chọn ZaloPay
        View.OnClickListener selectZaloListener = v -> selectPayment("ZaloPay");
        if (cardZaloPay != null) cardZaloPay.setOnClickListener(selectZaloListener);
        View layoutZalo = view.findViewById(R.id.layout_payment_zalopay);
        if (layoutZalo != null) layoutZalo.setOnClickListener(selectZaloListener);
        if (radioZaloPay != null) radioZaloPay.setOnClickListener(selectZaloListener);

        // Trạng thái ban đầu: chưa chọn phương thức nào
        resetPaymentSelection();

        btnPayNow.setOnClickListener(v -> handlePayment());
    }

    @Override
    public void onResume() {
        super.onResume();
        if (isWaitingPayment && pendingAppointmentId != null) {
            checkPaymentStatusAndNavigate(pendingAppointmentId);
        }
    }

    private void checkPaymentStatusAndNavigate(String apptId) {
        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        if (btnPayNow != null) btnPayNow.setEnabled(false);

        paymentRepository.getPaymentStatus(apptId, res -> {
            if (!isAdded()) return;

            if (progressBar != null) progressBar.setVisibility(View.GONE);
            if (btnPayNow != null) btnPayNow.setEnabled(true);

            if (res != null && res.isSuccess() && res.getData() != null) {
                AppointmentDto appt = res.getData();
                String payStatus = appt.getPaymentStatus();
                String apptStatus = appt.getStatus();

                if ("PAID".equalsIgnoreCase(payStatus) || "CONFIRMED".equalsIgnoreCase(apptStatus)) {
                    isWaitingPayment = false;
                    pendingAppointmentId = null;
                    AppointmentReminders.update(requireContext(), appt);
                    navigateToConfirmation(appt);
                }
            }
        });
    }

    private void resetPaymentSelection() {
        selectedPaymentMethod = null;
        int strokeMuted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        int strokeWidth1dp = dpToPx(1);

        if (radioMomo != null) radioMomo.setChecked(false);
        if (radioZaloPay != null) radioZaloPay.setChecked(false);

        if (cardMomo != null) {
            cardMomo.setStrokeColor(strokeMuted);
            cardMomo.setStrokeWidth(strokeWidth1dp);
        }

        if (cardZaloPay != null) {
            cardZaloPay.setStrokeColor(strokeMuted);
            cardZaloPay.setStrokeWidth(strokeWidth1dp);
        }
    }

    private void selectPayment(String method) {
        selectedPaymentMethod = method;
        boolean isMomo = "MoMo Wallet".equals(method);

        int brandPrimary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int strokeMuted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        int strokeWidthSelected = dpToPx(2);
        int strokeWidthNormal = dpToPx(1);

        if (radioMomo != null) radioMomo.setChecked(isMomo);
        if (radioZaloPay != null) radioZaloPay.setChecked(!isMomo);

        if (cardMomo != null) {
            cardMomo.setStrokeColor(isMomo ? brandPrimary : strokeMuted);
            cardMomo.setStrokeWidth(isMomo ? strokeWidthSelected : strokeWidthNormal);
        }

        if (cardZaloPay != null) {
            cardZaloPay.setStrokeColor(!isMomo ? brandPrimary : strokeMuted);
            cardZaloPay.setStrokeWidth(!isMomo ? strokeWidthSelected : strokeWidthNormal);
        }
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        );
    }

    private void handlePayment() {
        // Kiểm tra xem đã chọn phương thức thanh toán chưa
        if (selectedPaymentMethod == null || selectedPaymentMethod.trim().isEmpty()) {
            Toast.makeText(requireContext(), "Please select a payment method", Toast.LENGTH_SHORT).show();
            return;
        }

        if (petId == null || clinicId == null || serviceId == null || appointmentDate == null || appointmentTime == null) {
            Toast.makeText(requireContext(), "Missing appointment booking details", Toast.LENGTH_SHORT).show();
            return;
        }

        // Hiển thị loading, vô hiệu hóa nút nhưng giữ nguyên nhãn nút "Pay now"
        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        btnPayNow.setEnabled(false);

        CreatePaymentRequest req = new CreatePaymentRequest(
                petId,
                clinicId,
                serviceId,
                appointmentDate,
                appointmentTime,
                selectedPaymentMethod
        );

        paymentRepository.createPayment(req, res -> {
            if (!isAdded()) return;

            if (progressBar != null) progressBar.setVisibility(View.GONE);
            btnPayNow.setEnabled(true);

            if (res != null && res.isSuccess() && res.getData() != null) {
                PaymentResponseDto paymentRes = res.getData();
                pendingAppointmentId = paymentRes.getAppointmentId();
                isWaitingPayment = true;

                String paymentUrl = paymentRes.getPaymentUrl();
                if (paymentUrl != null && !paymentUrl.trim().isEmpty()) {
                    openPaymentUrl(paymentUrl);
                } else {
                    Toast.makeText(requireContext(), "Unable to retrieve payment link", Toast.LENGTH_SHORT).show();
                }
            } else {
                String msg = res != null && res.getMessage() != null ? res.getMessage() : "Failed to initialize payment";
                Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void openPaymentUrl(String url) {
        if (url == null || url.trim().isEmpty()) {
            Toast.makeText(requireContext(), "Payment URL not found", Toast.LENGTH_SHORT).show();
            return;
        }

        String payUrl = url.trim();
        if (!payUrl.startsWith("http://") && !payUrl.startsWith("https://")) {
            Toast.makeText(requireContext(), "Invalid payment URL (must start with http:// or https://)", Toast.LENGTH_LONG).show();
            return;
        }

        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(payUrl));
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), "No browser app found to open payment page", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Unable to open payment page: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void navigateToConfirmation(AppointmentDto appt) {
        UserDto currentUser = sessionManager.getUser();
        Bundle bundle = new Bundle();

        if (appt != null) {
            bundle.putString("bookingId", appt.getBookingCode() != null ? appt.getBookingCode() : appt.getId());
            bundle.putString("customerName", appt.getCustomerName() != null && !appt.getCustomerName().isEmpty() ? appt.getCustomerName() : (currentUser != null ? currentUser.getFullName() : ""));
            bundle.putString("customerEmail", appt.getCustomerEmail() != null && !appt.getCustomerEmail().isEmpty() ? appt.getCustomerEmail() : (currentUser != null ? currentUser.getEmail() : ""));
            bundle.putString("clinicName", appt.getClinicName() != null ? appt.getClinicName() : clinicName);
            bundle.putString("petName", appt.getPetName() != null ? appt.getPetName() : petName);
            bundle.putString("pet_id", appt.getPetId());
            bundle.putString("serviceName", appt.getServiceName() != null ? appt.getServiceName() : serviceName);
            bundle.putString("appointmentDate", appt.getAppointmentDate() != null ? appt.getAppointmentDate() : appointmentDate);
            bundle.putString("appointmentTime", appt.getAppointmentTime() != null ? appt.getAppointmentTime() : appointmentTime);
            bundle.putString("paymentMethod", appt.getPaymentMethod() != null ? appt.getPaymentMethod() : selectedPaymentMethod);
        } else {
            bundle.putString("bookingId", "");
            bundle.putString("customerName", currentUser != null ? currentUser.getFullName() : "");
            bundle.putString("customerEmail", currentUser != null ? currentUser.getEmail() : "");
            bundle.putString("clinicName", clinicName);
            bundle.putString("petName", petName);
            bundle.putString("serviceName", serviceName);
            bundle.putString("appointmentDate", appointmentDate);
            bundle.putString("appointmentTime", appointmentTime);
            bundle.putString("paymentMethod", selectedPaymentMethod);
        }

        Toast.makeText(requireContext(), "Booking & payment successful!", Toast.LENGTH_SHORT).show();

        try {
            Navigation.findNavController(requireView()).navigate(R.id.action_payment_to_confirmation, bundle);
        } catch (Exception e) {
            try {
                Navigation.findNavController(requireView()).navigate(R.id.confirmation, bundle);
            } catch (Exception ex) {
                try {
                    Navigation.findNavController(requireView()).navigate(R.id.upcoming_appointment);
                } catch (Exception ignored) {}
            }
        }
    }

    private String formatDateTime(String dateStr, String timeStr) {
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
