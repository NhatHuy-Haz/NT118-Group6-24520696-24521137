package com.example.nt118_group6_24520696_24521137.feature.auth;

import com.example.nt118_group6_24520696_24521137.R;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.google.android.material.button.MaterialButton;
import java.util.Locale;

public class auth_otp_verification extends Fragment {

    private AuthViewModel authViewModel;

    private EditText etOtp1, etOtp2, etOtp3, etOtp4, etOtp5, etOtp6;
    private EditText[] otpInputs;
    private TextView tvVerificationSubtitle, tvResendLabel;
    private MaterialButton btnVerify, btnBack;

    private String email = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_auth_otp_verification, container, false);

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        if (getArguments() != null) {
            email = getArguments().getString("email", "");
        }

        tvVerificationSubtitle = view.findViewById(R.id.tv_verification_subtitle);
        tvResendLabel = view.findViewById(R.id.tv_resend_label);
        btnVerify = view.findViewById(R.id.btn_verify);
        btnBack = view.findViewById(R.id.btn_back);

        etOtp1 = view.findViewById(R.id.et_otp1);
        etOtp2 = view.findViewById(R.id.et_otp2);
        etOtp3 = view.findViewById(R.id.et_otp3);
        etOtp4 = view.findViewById(R.id.et_otp4);
        etOtp5 = view.findViewById(R.id.et_otp5);
        etOtp6 = view.findViewById(R.id.et_otp6);

        otpInputs = new EditText[]{etOtp1, etOtp2, etOtp3, etOtp4, etOtp5, etOtp6};

        setupOtpInputFlow();
        setupListeners(view);
        setupObservers(view);

        // Khởi động bộ đếm thời gian OTP và đếm ngược gửi lại
        authViewModel.restoreOtpTimers(email);

        return view;
    }

    private void setupOtpInputFlow() {
        for (int i = 0; i < otpInputs.length; i++) {
            final int index = i;

            otpInputs[i].addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    if (s != null && s.length() == 1 && index < otpInputs.length - 1) {
                        otpInputs[index + 1].requestFocus();
                    }
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });

            otpInputs[i].setOnKeyListener((v, keyCode, event) -> {
                if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DEL) {
                    if (otpInputs[index].getText().length() == 0 && index > 0) {
                        otpInputs[index - 1].requestFocus();
                        otpInputs[index - 1].setText("");
                        return true;
                    }
                }
                return false;
            });
        }
    }

    private void setupListeners(View view) {
        btnVerify.setOnClickListener(v -> performVerifyOtp(view));

        tvResendLabel.setOnClickListener(v -> {
            if (Boolean.TRUE.equals(authViewModel.getIsResendEnabled().getValue())) {
                authViewModel.sendOtp(email);
            }
        });

        btnBack.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());
    }

    private void setupObservers(View view) {
        // Cập nhật phụ đề với email và thời gian hết hạn OTP
        authViewModel.getOtpExpiresInSeconds().observe(getViewLifecycleOwner(), seconds -> {
            int mins = (seconds != null ? seconds : 0) / 60;
            int secs = (seconds != null ? seconds : 0) % 60;
            String timeText = String.format(Locale.getDefault(), "%02d:%02d", mins, secs);

            String baseSubtitle = getString(R.string.otp_subtitle);
            if (!email.isEmpty()) {
                baseSubtitle += "\n(" + email + ")";
            }

            if (seconds != null && seconds > 0) {
                tvVerificationSubtitle.setText(baseSubtitle + "\n" + getString(R.string.otp_expires_in, timeText));
            } else {
                tvVerificationSubtitle.setText(baseSubtitle + "\n" + getString(R.string.otp_expired));
            }
            updateActions();
        });

        // Cập nhật nút gửi lại OTP và thời gian chờ
        authViewModel.getResendAfterSeconds().observe(getViewLifecycleOwner(), seconds -> updateActions());
        authViewModel.getIsResendEnabled().observe(getViewLifecycleOwner(), enabled -> updateActions());

        // Observer khi yêu cầu gửi lại OTP
        authViewModel.getSendOtpState().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) return;
            updateActions();
            if (resource.isSuccess()) {
                Toast.makeText(requireContext(), resource.getMessage(), Toast.LENGTH_SHORT).show();
                clearOtpInputs();
                authViewModel.resetSendOtpState();
            } else if (resource.isError()) {
                Toast.makeText(requireContext(), resource.getMessage(), Toast.LENGTH_LONG).show();
            }
        });

        // Observer khi xác minh OTP
        authViewModel.getVerifyOtpState().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) return;

            if (resource.isLoading()) {
                updateActions();
            } else if (resource.isSuccess()) {
                updateActions();
                Toast.makeText(requireContext(), resource.getMessage(), Toast.LENGTH_SHORT).show();

                String resetToken = "";
                if (resource.getData() != null) {
                    resetToken = resource.getData().getResetToken();
                }

                Bundle bundle = new Bundle();
                bundle.putString("reset_token", resetToken);
                bundle.putString("email", email);

                authViewModel.resetVerifyOtpState();
                Navigation.findNavController(view).navigate(R.id.action_auth_otp_to_auth_new_pwd, bundle);
            } else if (resource.isError()) {
                updateActions();
                Toast.makeText(requireContext(), resource.getMessage(), Toast.LENGTH_LONG).show();
                clearOtpInputs();
            }
        });
    }

    private void performVerifyOtp(View view) {
        StringBuilder codeBuilder = new StringBuilder();
        for (EditText input : otpInputs) {
            if (input != null && input.getText() != null) {
                codeBuilder.append(input.getText().toString().trim());
            }
        }

        String code = codeBuilder.toString();
        if (code.length() < 6) {
            Toast.makeText(requireContext(), "Please enter 6 digits OTP ", Toast.LENGTH_SHORT).show();
            return;
        }

        authViewModel.verifyOtp(email, code);
    }

    private void clearOtpInputs() {
        for (EditText input : otpInputs) {
            if (input != null) input.setText("");
        }
        if (otpInputs[0] != null) otpInputs[0].requestFocus();
    }

    private void updateActions() {
        boolean sending = authViewModel.getSendOtpState().getValue() != null
                && authViewModel.getSendOtpState().getValue().isLoading();
        boolean verifying = authViewModel.getVerifyOtpState().getValue() != null
                && authViewModel.getVerifyOtpState().getValue().isLoading();
        boolean busy = sending || verifying;
        int cooldown = authViewModel.getResendAfterSeconds().getValue() == null ? 0
                : authViewModel.getResendAfterSeconds().getValue();
        int validity = authViewModel.getOtpExpiresInSeconds().getValue() == null ? 0
                : authViewModel.getOtpExpiresInSeconds().getValue();
        tvResendLabel.setEnabled(!busy && cooldown <= 0);
        tvResendLabel.setText(sending ? getString(R.string.otp_sending)
                : cooldown > 0 ? getString(R.string.otp_resend_wait, cooldown) : getString(R.string.otp_resend));
        tvResendLabel.setTextColor(ContextCompat.getColor(requireContext(),
                tvResendLabel.isEnabled() ? R.color.brand_primary : R.color.txt_secondary));
        btnVerify.setEnabled(!busy && validity > 0);
        btnVerify.setText(verifying ? R.string.otp_verifying : R.string.otp_verify);
        btnBack.setEnabled(!busy);
        for (EditText input : otpInputs) input.setEnabled(!busy);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        authViewModel.stopOtpTimers();
    }
}
