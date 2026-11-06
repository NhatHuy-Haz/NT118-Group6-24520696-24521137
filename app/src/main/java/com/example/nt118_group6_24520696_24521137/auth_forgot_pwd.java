package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class auth_forgot_pwd extends Fragment {

    private AuthViewModel authViewModel;
    private TextInputLayout tilEmail;
    private TextInputEditText etEmail;
    private MaterialButton btnSendOtp, btnBack;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_auth_forgot_pwd, container, false);

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        tilEmail = view.findViewById(R.id.til_email);
        etEmail = view.findViewById(R.id.et_email);
        btnSendOtp = view.findViewById(R.id.btn_send_otp);
        btnBack = view.findViewById(R.id.btn_back);

        btnSendOtp.setOnClickListener(v -> performSendOtp(view));
        btnBack.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        setupObservers(view);

        return view;
    }

    private void setupObservers(View view) {
        authViewModel.getSendOtpState().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) return;

            if (resource.isLoading()) {
                setLoadingState(true);
            } else if (resource.isSuccess()) {
                setLoadingState(false);
                Toast.makeText(requireContext(), resource.getMessage(), Toast.LENGTH_SHORT).show();

                String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
                int expiresIn = 300;
                int resendAfter = 60;
                if (resource.getData() != null) {
                    if (resource.getData().getOtpExpiresIn() > 0) {
                        expiresIn = resource.getData().getOtpExpiresIn();
                    }
                    if (resource.getData().getResendAfter() > 0) {
                        resendAfter = resource.getData().getResendAfter();
                    }
                }

                Bundle bundle = new Bundle();
                bundle.putString("email", email);
                bundle.putInt("otp_expires_in", expiresIn);
                bundle.putInt("resend_after", resendAfter);

                authViewModel.resetSendOtpState();
                Navigation.findNavController(view).navigate(R.id.action_auth_forgot_pwd_to_auth_otp, bundle);
            } else if (resource.isError()) {
                setLoadingState(false);
                Toast.makeText(requireContext(), resource.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void performSendOtp(View view) {
        if (tilEmail != null) tilEmail.setError(null);

        String email = etEmail != null && etEmail.getText() != null
                ? etEmail.getText().toString().trim() : "";

        if (TextUtils.isEmpty(email)) {
            if (tilEmail != null) tilEmail.setError("Please enter your email");
            if (etEmail != null) etEmail.requestFocus();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            if (tilEmail != null) tilEmail.setError("Email is not valid");
            if (etEmail != null) etEmail.requestFocus();
            return;
        }

        authViewModel.sendOtp(email);
    }

    private void setLoadingState(boolean isLoading) {
        if (btnSendOtp != null) {
            btnSendOtp.setEnabled(!isLoading);
            btnSendOtp.setText(isLoading ? "Sending OTP..." : "Send OTP");
        }
        if (etEmail != null) etEmail.setEnabled(!isLoading);
        if (btnBack != null) btnBack.setEnabled(!isLoading);
    }
}
