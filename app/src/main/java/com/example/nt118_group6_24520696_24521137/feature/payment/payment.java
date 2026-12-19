package com.example.nt118_group6_24520696_24521137.feature.payment;

import com.example.nt118_group6_24520696_24521137.R;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import com.example.nt118_group6_24520696_24521137.data.repository.AppointmentRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.PaymentRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.ProfileRepository;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.radiobutton.MaterialRadioButton;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class payment extends Fragment {

    // Mã phương thức gửi lên backend. Backend chuẩn hóa STRIPE -> thẻ, PAY_AT_CLINIC -> tiền mặt.
    private static final String METHOD_STRIPE = "STRIPE";
    private static final String METHOD_PAY_AT_CLINIC = "PAY_AT_CLINIC";

    private static final String LABEL_STRIPE = "Credit Card";
    private static final String LABEL_PAY_AT_CLINIC = "Pay at Clinic";

    private static final int MAX_STATUS_CHECKS = 4;
    private static final long STATUS_CHECK_INTERVAL_MS = 2000L;

    private MaterialCardView cardStripe, cardDirect;
    private MaterialRadioButton radioStripe, radioDirect;
    private MaterialButton btnPayNow;
    private ProgressBar progressBar;

    private String selectedPaymentMethod = null; // Ban đầu chưa chọn phương thức nào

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

    private final Handler statusHandler = new Handler(Looper.getMainLooper());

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
        cardStripe = view.findViewById(R.id.card_payment_stripe);
        cardDirect = view.findViewById(R.id.card_payment_direct);
        radioStripe = view.findViewById(R.id.radio_stripe);
        radioDirect = view.findViewById(R.id.radio_direct);
        btnPayNow = view.findViewById(R.id.btn_pay_now);
        progressBar = view.findViewById(R.id.progress_bar);

        View cardBack = view.findViewById(R.id.card_back);
        if (cardBack != null) {
            cardBack.setOnClickListener(v -> Navigation.findNavController(view).navigateUp());
        }

        // Cho phép bấm vào card, layout hoặc radio để chọn thanh toán thẻ qua Stripe
        View.OnClickListener selectStripeListener = v -> selectPayment(METHOD_STRIPE);
        if (cardStripe != null) cardStripe.setOnClickListener(selectStripeListener);
        View layoutStripe = view.findViewById(R.id.layout_payment_stripe);
        if (layoutStripe != null) layoutStripe.setOnClickListener(selectStripeListener);
        if (radioStripe != null) radioStripe.setOnClickListener(selectStripeListener);

        // Cho phép bấm vào card, layout hoặc radio để chọn thanh toán tại phòng khám
        View.OnClickListener selectDirectListener = v -> selectPayment(METHOD_PAY_AT_CLINIC);
        if (cardDirect != null) cardDirect.setOnClickListener(selectDirectListener);
        View layoutDirect = view.findViewById(R.id.layout_payment_direct);
        if (layoutDirect != null) layoutDirect.setOnClickListener(selectDirectListener);
        if (radioDirect != null) radioDirect.setOnClickListener(selectDirectListener);

        // Trạng thái ban đầu: chưa chọn phương thức nào
        resetPaymentSelection();

        if (btnPayNow != null) {
            btnPayNow.setOnClickListener(v -> handlePayment());
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (isWaitingPayment && pendingAppointmentId != null) {
            checkPaymentStatusAndNavigate(pendingAppointmentId);
        }
    }

    @Override
    public void onDestroyView() {
        statusHandler.removeCallbacksAndMessages(null);
        super.onDestroyView();
    }

    private void checkPaymentStatusAndNavigate(String apptId) {
        checkPaymentStatusAndNavigate(apptId, 0);
    }

    private void checkPaymentStatusAndNavigate(String apptId, int attempt) {
        if (!isAdded()) return;

        if (attempt == 0) {
            showLoading(true);
        }

        paymentRepository.getPaymentStatus(apptId, res -> {
            if (!isAdded()) return;

            if (res != null && res.isSuccess() && res.getData() != null) {
                AppointmentDto appt = res.getData();
                String payStatus = appt.getPaymentStatus();
                String apptStatus = appt.getStatus();

                if ("PAID".equalsIgnoreCase(payStatus) || "CONFIRMED".equalsIgnoreCase(apptStatus)) {
                    isWaitingPayment = false;
                    pendingAppointmentId = null;
                    showLoading(false);
                    navigateToConfirmation(appt);
                    return;
                }
            }

            if (attempt + 1 < MAX_STATUS_CHECKS) {
                statusHandler.postDelayed(() -> {
                    if (isAdded() && isWaitingPayment && pendingAppointmentId != null) {
                        checkPaymentStatusAndNavigate(pendingAppointmentId, attempt + 1);
                    }
                }, STATUS_CHECK_INTERVAL_MS);
            } else {
                showLoading(false);
                Toast.makeText(requireContext(),
                        "Payment not completed yet. You can try again.",
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void resetPaymentSelection() {
        selectedPaymentMethod = null;
        int strokeMuted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        int strokeWidth1dp = dpToPx(1);

        if (radioStripe != null) radioStripe.setChecked(false);
        if (radioDirect != null) radioDirect.setChecked(false);

        if (cardStripe != null) {
            cardStripe.setStrokeColor(strokeMuted);
            cardStripe.setStrokeWidth(strokeWidth1dp);
        }

        if (cardDirect != null) {
            cardDirect.setStrokeColor(strokeMuted);
            cardDirect.setStrokeWidth(strokeWidth1dp);
        }
    }

    private void selectPayment(String method) {
        selectedPaymentMethod = method;
        boolean isStripe = METHOD_STRIPE.equals(method);

        int brandPrimary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int strokeMuted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        int strokeWidthSelected = dpToPx(2);
        int strokeWidthNormal = dpToPx(1);

        if (radioStripe != null) radioStripe.setChecked(isStripe);
        if (radioDirect != null) radioDirect.setChecked(!isStripe);

        if (cardStripe != null) {
            cardStripe.setStrokeColor(isStripe ? brandPrimary : strokeMuted);
            cardStripe.setStrokeWidth(isStripe ? strokeWidthSelected : strokeWidthNormal);
        }

        if (cardDirect != null) {
            cardDirect.setStrokeColor(!isStripe ? brandPrimary : strokeMuted);
            cardDirect.setStrokeWidth(!isStripe ? strokeWidthSelected : strokeWidthNormal);
        }
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        );
    }

    private void showLoading(boolean show) {
        if (progressBar != null) {
            progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        }
        if (btnPayNow != null) {
            btnPayNow.setEnabled(!show);
        }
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
        showLoading(true);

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

            showLoading(false);

            if (res == null || !res.isSuccess() || res.getData() == null) {
                if (res != null && AppointmentRepository.SLOT_FULLY_BOOKED_CODE.equals(res.getErrorCode())) {
                    Toast.makeText(requireContext(),
                            AppointmentRepository.SLOT_FULLY_BOOKED_MESSAGE,
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                String msg = res != null && res.getMessage() != null ? res.getMessage() : "Failed to initialize payment";
                Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
                return;
            }

            PaymentResponseDto paymentRes = res.getData();

            if (METHOD_STRIPE.equals(selectedPaymentMethod)) {
                String checkoutUrl = paymentRes.getCheckoutUrl();
                if (checkoutUrl == null || checkoutUrl.trim().isEmpty()) {
                    Toast.makeText(requireContext(), "Unable to retrieve payment link", Toast.LENGTH_SHORT).show();
                    return;
                }

                String apptId = paymentRes.getAppointmentId();
                if ((apptId == null || apptId.trim().isEmpty()) && paymentRes.getAppointment() != null) {
                    apptId = paymentRes.getAppointment().getId();
                }
                pendingAppointmentId = apptId;
                isWaitingPayment = apptId != null && !apptId.trim().isEmpty();

                openPaymentUrl(checkoutUrl);
                return;
            }

            // Pay at Clinic: backend đã tạo/chốt lịch hẹn, chuyển thẳng tới xác nhận.
            AppointmentDto appt = paymentRes.getAppointment();
            if (appt != null) {
                navigateToConfirmation(appt);
            } else {
                navigateToConfirmationLocal(paymentRes.getBookingCode());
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

    private String displayPaymentMethod() {
        return METHOD_STRIPE.equals(selectedPaymentMethod) ? LABEL_STRIPE : LABEL_PAY_AT_CLINIC;
    }

    private void navigateToConfirmation(AppointmentDto appt) {
        UserDto currentUser = sessionManager.getUser();
        Bundle bundle = new Bundle();

        if (appt != null) {
            String method = appt.getPaymentMethod();
            if (method == null || method.trim().isEmpty()) {
                method = displayPaymentMethod();
            }

            bundle.putString("bookingId", appt.getBookingCode() != null ? appt.getBookingCode() : appt.getId());
            bundle.putString("customerName", appt.getCustomerName() != null && !appt.getCustomerName().isEmpty() ? appt.getCustomerName() : (currentUser != null ? currentUser.getFullName() : ""));
            bundle.putString("customerEmail", appt.getCustomerEmail() != null && !appt.getCustomerEmail().isEmpty() ? appt.getCustomerEmail() : (currentUser != null ? currentUser.getEmail() : ""));
            bundle.putString("clinicName", appt.getClinicName() != null ? appt.getClinicName() : clinicName);
            bundle.putString("petName", appt.getPetName() != null ? appt.getPetName() : petName);
            bundle.putString("serviceName", appt.getServiceName() != null ? appt.getServiceName() : serviceName);
            bundle.putString("appointmentDate", appt.getAppointmentDate() != null ? appt.getAppointmentDate() : appointmentDate);
            bundle.putString("appointmentTime", appt.getAppointmentTime() != null ? appt.getAppointmentTime() : appointmentTime);
            bundle.putString("paymentMethod", method);

            boolean payAtClinic = method.toLowerCase(Locale.US).contains("clinic");
            Toast.makeText(requireContext(),
                    payAtClinic ? "Appointment confirmed. Please pay at the clinic." : "Appointment & payment confirmed!",
                    Toast.LENGTH_LONG).show();
        } else {
            bundle.putString("bookingId", "");
            bundle.putString("customerName", currentUser != null ? currentUser.getFullName() : "");
            bundle.putString("customerEmail", currentUser != null ? currentUser.getEmail() : "");
            bundle.putString("clinicName", clinicName);
            bundle.putString("petName", petName);
            bundle.putString("serviceName", serviceName);
            bundle.putString("appointmentDate", appointmentDate);
            bundle.putString("appointmentTime", appointmentTime);
            bundle.putString("paymentMethod", displayPaymentMethod());
        }

        navigateWithBundle(bundle);
    }

    private void navigateToConfirmationLocal(String bookingCode) {
        UserDto currentUser = sessionManager.getUser();
        Bundle bundle = new Bundle();
        bundle.putString("bookingId", bookingCode != null ? bookingCode : "");
        bundle.putString("customerName", currentUser != null ? currentUser.getFullName() : "");
        bundle.putString("customerEmail", currentUser != null ? currentUser.getEmail() : "");
        bundle.putString("clinicName", clinicName);
        bundle.putString("petName", petName);
        bundle.putString("serviceName", serviceName);
        bundle.putString("appointmentDate", appointmentDate);
        bundle.putString("appointmentTime", appointmentTime);
        bundle.putString("paymentMethod", displayPaymentMethod());

        Toast.makeText(requireContext(), "Appointment confirmed. Please pay at the clinic.", Toast.LENGTH_LONG).show();

        navigateWithBundle(bundle);
    }

    private void navigateWithBundle(Bundle bundle) {
        try {
            Navigation.findNavController(requireView()).navigate(R.id.action_payment_to_confirmation, bundle);
        } catch (Exception e) {
            try {
                Navigation.findNavController(requireView()).navigate(R.id.confirmation, bundle);
            } catch (Exception ex) {
                try {
                    Navigation.findNavController(requireView()).navigate(R.id.upcoming_appointment);
                } catch (Exception ignored) {
                }
            }
        }
    }

    private String formatDateTime(String dateStr, String timeStr) {
        String dateFormatted = dateStr != null ? dateStr : "";
        if (dateStr != null) {
            try {
                String clean = dateStr.contains("T") ? dateStr.substring(0, dateStr.indexOf("T")) : dateStr;
                Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(clean);
                if (d != null) {
                    dateFormatted = new SimpleDateFormat("MMM d, yyyy", Locale.US).format(d);
                }
            } catch (Exception ignored) {
            }
        }

        String timeFormatted = timeStr != null ? timeStr : "";
        if (timeStr != null) {
            try {
                String clean = timeStr.length() > 5 ? timeStr.substring(0, 5) : timeStr;
                Date t = new SimpleDateFormat("HH:mm", Locale.US).parse(clean);
                if (t != null) {
                    timeFormatted = new SimpleDateFormat("hh:mm a", Locale.US).format(t);
                }
            } catch (Exception ignored) {
            }
        }

        return (dateFormatted + (timeFormatted.isEmpty() ? "" : " • " + timeFormatted)).trim();
    }
}
